package com.example.ABC.copywriting;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.example.ABC.copywriting.Dto.GenerateCopyRequest;
import com.example.ABC.copywriting.Service.CopyGenerationService;
import com.example.ABC.copywriting.Service.OpenRouterClient;
import com.example.ABC.repository.CopyRepository;
import com.example.ABC.repository.CopyVersionRepository;

@SpringBootTest
@Transactional
class CopyGenerationIntegrationTest {

    @Autowired
    private CopyGenerationService service;

    @Autowired
    private CopyRepository copyRepository;

    @Autowired
    private CopyVersionRepository versionRepository;

    // 只模擬生成器，FR-04 使用真正的 Service
    @MockitoBean
    private OpenRouterClient openRouterClient;

    @Test
    void realComplianceShouldRejectHighRiskCopy() {

        String testJson = """
                {
                  "title": "燕麥飲",
                  "bullets": [
                    "含有燕麥",
                    "治療高血壓",
                    "改善糖尿病"
                  ],
                  "description": "每天飲用可以治療失眠。"
                }
                """;

        when(openRouterClient.generate(anyString()))
                .thenReturn(
                        new OpenRouterClient.GenerationResult(
                                testJson,
                                "test-model"
                        )
                );

        long copyCount = copyRepository.count();
        long versionCount = versionRepository.count();

        var error = assertThrows(
                ResponseStatusException.class,
                () -> service.generate(
                        new GenerateCopyRequest(1L, "WEBSITE"))
        );

        assertEquals(422, error.getStatusCode().value());

        assertEquals(
                "生成文案含高風險內容，請重新生成或調整商品資料",
                error.getReason()
        );

        assertEquals(copyCount, copyRepository.count());
        assertEquals(versionCount, versionRepository.count());
    }
}
