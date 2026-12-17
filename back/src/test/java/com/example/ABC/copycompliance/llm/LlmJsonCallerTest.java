package com.example.ABC.copycompliance.llm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.example.ABC.copycompliance.common.exception.LlmBadResponseException;
import com.example.ABC.copycompliance.common.exception.LlmRateLimitedException;
import com.example.ABC.copycompliance.compliance.dto.LlmCheckResult;

import tools.jackson.databind.json.JsonMapper;

/**
 * LlmJsonCaller 的單元測試。
 * mock LlmClient（不真的呼叫外部服務），用真的 JsonMapper 測解析、驗證與重試。
 */
@ExtendWith(MockitoExtension.class)
class LlmJsonCallerTest {

    /** 測試用的回傳 DTO */
    record SampleResult(List<String> items) {
    }

    @Mock
    private LlmClient llmClient;

    private LlmJsonCaller caller;

    @BeforeEach
    void setUp() {
        caller = new LlmJsonCaller(llmClient, JsonMapper.builder().build());
    }

    @Test
    @DisplayName("合法 JSON 直接解析成 DTO，只呼叫一次")
    void parsesPlainJson() {
        when(llmClient.chat(anyString(), anyString(), any(LlmOptions.class)))
                .thenReturn("{\"items\": [\"a\", \"b\"]}");

        SampleResult result = callSample();

        assertEquals(List.of("a", "b"), result.items());
        verify(llmClient, times(1)).chat(anyString(), anyString(), any(LlmOptions.class));
    }

    @Test
    @DisplayName("模型把 JSON 包在 markdown 裡或前後加說明文字時仍能解析")
    void parsesJsonWrappedInMarkdown() {
        when(llmClient.chat(anyString(), anyString(), any(LlmOptions.class)))
                .thenReturn("好的，結果如下：\n```json\n{\"items\": [\"a\"]}\n```\n以上供參考。");

        assertEquals(List.of("a"), callSample().items());
    }

    @Test
    @DisplayName("第一次回傳不是合法 JSON 時重試一次，第二次成功就回傳")
    void retriesOnceOnInvalidJson() {
        when(llmClient.chat(anyString(), anyString(), any(LlmOptions.class)))
                .thenReturn("這不是 JSON")
                .thenReturn("{\"items\": [\"ok\"]}");

        assertEquals(List.of("ok"), callSample().items());
        verify(llmClient, times(2)).chat(anyString(), anyString(), any(LlmOptions.class));
    }

    @Test
    @DisplayName("第一次驗證不通過（items 為空）時重試一次")
    void retriesOnceOnValidationFailure() {
        when(llmClient.chat(anyString(), anyString(), any(LlmOptions.class)))
                .thenReturn("{\"items\": []}")
                .thenReturn("{\"items\": [\"ok\"]}");

        assertEquals(List.of("ok"), callSample().items());
        verify(llmClient, times(2)).chat(anyString(), anyString(), any(LlmOptions.class));
    }

    @Test
    @DisplayName("兩次都失敗時丟 LlmBadResponseException，且總共只呼叫兩次")
    void throwsAfterTwoFailedAttempts() {
        when(llmClient.chat(anyString(), anyString(), any(LlmOptions.class)))
                .thenReturn("不是 JSON");

        assertThrows(LlmBadResponseException.class, this::callSample);
        verify(llmClient, times(2)).chat(anyString(), anyString(), any(LlmOptions.class));
    }

    @Test
    @DisplayName("速率限制不重試，例外直接往上拋")
    void doesNotRetryOnRateLimit() {
        when(llmClient.chat(anyString(), anyString(), any(LlmOptions.class)))
                .thenThrow(new LlmRateLimitedException("AI 服務忙碌中或額度不足，請稍後再試"));

        assertThrows(LlmRateLimitedException.class, this::callSample);
        verify(llmClient, times(1)).chat(anyString(), anyString(), any(LlmOptions.class));
    }

    @Test
    @DisplayName("帶圖片時走 chatWithImage，不走 chat")
    void usesChatWithImageWhenImagePresent() {
        when(llmClient.chatWithImage(anyString(), anyString(), any(LlmImage.class), any(LlmOptions.class)))
                .thenReturn("{\"items\": [\"img\"]}");

        SampleResult result = caller.call("sys", "user",
                new LlmImage(new byte[] { 1, 2, 3 }, "image/png"),
                LlmOptions.forCheck(), SampleResult.class,
                r -> r.items() != null && !r.items().isEmpty());

        assertEquals(List.of("img"), result.items());
        verify(llmClient, never()).chat(anyString(), anyString(), any(LlmOptions.class));
    }

    @Test
    @DisplayName("extractJson：只取第一個 { 到最後一個 }，邊界情況不爆掉")
    void extractJsonBoundaries() {
        assertEquals("{\"a\":1}", LlmJsonCaller.extractJson("前綴 {\"a\":1} 後綴"));
        assertEquals("沒有大括號", LlmJsonCaller.extractJson("沒有大括號"));
        assertEquals("", LlmJsonCaller.extractJson(null));
    }


    @Test
    @DisplayName("FR-04 DTO：模型多回未知欄位時仍能解析，不整批失敗")
    void parsesFr04DtoWithUnknownFields() {
        when(llmClient.chat(anyString(), anyString(), any(LlmOptions.class)))
                .thenReturn("{\"findings\": [{\"field\": \"DESCRIPTION\", \"bulletIndex\": null,"
                        + "\"matchedText\": \"有助降血壓\", \"riskLevel\": \"HIGH\","
                        + "\"legalBasis\": \"準則第 5 條第 1 款\", \"reason\": \"醫療效能宣稱\","
                        + "\"suggestion\": \"改為描述風味\", \"confidence\": 0.9, \"start\": 5}],"
                        + "\"summary\": \"模型自己加的欄位\"}");

        LlmCheckResult result = caller.call("sys", "user", LlmOptions.forCheck(),
                LlmCheckResult.class, r -> r.findings() != null);

        assertEquals(1, result.findings().size());
        assertEquals("有助降血壓", result.findings().get(0).matchedText());
    }

    private SampleResult callSample() {
        return caller.call("sys", "user", LlmOptions.forCheck(), SampleResult.class,
                r -> r.items() != null && !r.items().isEmpty());
    }
}
