package com.example.ABC.copywriting;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import com.example.ABC.copycompliance.compliance.ComplianceFinding;
import com.example.ABC.copycompliance.compliance.ComplianceCheckService;
import com.example.ABC.copycompliance.compliance.CopyText;
import com.example.ABC.copycompliance.compliance.RiskLevel;

import com.example.ABC.entity.Product;
import com.example.ABC.entity.Category;
import com.example.ABC.entity.CopyTemplate;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import com.example.ABC.copywriting.Dto.GenerateCopyRequest;
import com.example.ABC.copywriting.Prompt.CopyPromptBuilder;
import com.example.ABC.copywriting.Repository.CopyTemplateRepository;
import com.example.ABC.copywriting.Service.CopyGenerationService;
import com.example.ABC.copywriting.Service.LlmCopyContentParser;
import com.example.ABC.copywriting.Service.OpenRouterClient;
import com.example.ABC.copycompliance.compliance.*;
import com.example.ABC.entity.*;
import com.example.ABC.repository.*;

import tools.jackson.databind.json.JsonMapper;

public class CopyGenerationServiceTest {
	 @Test
	    void highRiskCopyShouldBeRejected() {

	        var productRepo = mock(ProductRepository.class);
	        var templateRepo = mock(CopyTemplateRepository.class);
	        var copyRepo = mock(CopyRepository.class);
	        var versionRepo = mock(CopyVersionRepository.class);
	        var promptBuilder = mock(CopyPromptBuilder.class);
	        var router = mock(OpenRouterClient.class);
	        var compliance = mock(ComplianceCheckService.class);

	        var parser = new LlmCopyContentParser(
	                JsonMapper.builder().build());

	        var service = new CopyGenerationService(
	                productRepo,
	                templateRepo,
	                copyRepo,
	                versionRepo,
	                promptBuilder,
	                router,
	                parser,
	                compliance
	        );

	        var product = mock(Product.class);
	        var category = mock(Category.class);
	        var template = mock(CopyTemplate.class);

	        when(category.getId()).thenReturn(1L);
	        when(product.getCategory()).thenReturn(category);

	        when(productRepo.findById(1L))
	                .thenReturn(Optional.of(product));

	        when(templateRepo
	                .findFirstByCategory_IdAndChannelAndEnabledTrueOrderByVersionDesc(
	                        1L, "WEBSITE"))
	                .thenReturn(Optional.of(template));

	        when(promptBuilder.build(product, template))
	                .thenReturn("測試提示詞");

	        // 固定模擬 AI 回傳有問題的文案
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

	        when(router.generate(anyString()))
	                .thenReturn(new OpenRouterClient.GenerationResult(
	                        testJson, "test-model"));

	        // 模擬 FR-04 已發現高風險
	        var finding = mock(ComplianceFinding.class);

	        when(finding.riskLevel()).thenReturn(RiskLevel.HIGH);

	        when(compliance.check(eq(1L), any(CopyText.class)))
	                .thenReturn(List.of(finding));

	        // 執行 FR-02
	        var error = assertThrows(
	                ResponseStatusException.class,
	                () -> service.generate(
	                        new GenerateCopyRequest(1L, "WEBSITE"))
	        );

	        // 確認回傳 422
	        assertEquals(422, error.getStatusCode().value());

	        // 確認沒有寫入文案資料表
	        verify(copyRepo, never()).save(any());
	        verify(versionRepo, never()).save(any());

	        // 確認有呼叫 FR-04
	        verify(compliance).check(
	                eq(1L),
	                argThat(copy -> copy.bullets().contains("治療高血壓"))
	        );
	    }
}
