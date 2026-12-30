package com.example.ABC.copycompliance.llm;

import java.util.function.Predicate;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;

import com.example.ABC.copycompliance.common.exception.LlmBadResponseException;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * 呼叫 LLM 並把回覆解析成指定的 DTO（SPEC 5.3：輸出一律是 JSON 並驗證）。
 * 解析失敗或驗證不通過會重試 1 次，仍失敗就丟 LlmBadResponseException（502）。
 * 未驗證的內容不會被回傳，也就不會被存進資料庫。
 */
@Component
public class LlmJsonCaller {

    private static final Logger log = LoggerFactory.getLogger(LlmJsonCaller.class);
    private static final int MAX_ATTEMPTS = 2;

    private final LlmClient llmClient;
    private final JsonMapper jsonMapper;

    public LlmJsonCaller(LlmClient llmClient, JsonMapper jsonMapper) {
        this.llmClient = llmClient;
        this.jsonMapper = jsonMapper;
    }

    public String modelName() {
        return llmClient.modelName();
    }

    public <T> T call(String systemPrompt, String userPrompt, LlmOptions options, Class<T> type, Predicate<T> isValid) {
        return call(systemPrompt, userPrompt, null, options, type, isValid);
    }

    /** 同上，但附一張圖片給模型看；image 為 null 時就是一般的文字呼叫 */
    public <T> T call(String systemPrompt, String userPrompt, LlmImage image, LlmOptions options, Class<T> type,
            Predicate<T> isValid) {
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            String reply = image == null
                    ? llmClient.chat(systemPrompt, userPrompt, options)
                    : llmClient.chatWithImage(systemPrompt, userPrompt, image, options);
            try {
                T result = jsonMapper.readValue(extractJson(reply), type);
                if (result != null && isValid.test(result)) {
                    return result;
                }
                log.warn("LLM 回覆未通過驗證（第 {} 次），分類追蹤={}", attempt, MDC.get("classificationId"));
            } catch (JacksonException ex) {
                log.warn("LLM 回覆不是合法 JSON（第 {} 次），分類追蹤={}，例外類型={}",
                        attempt, MDC.get("classificationId"), ex.getClass().getSimpleName());
            }
        }
        throw new LlmBadResponseException("AI 回應格式錯誤，請再試一次");
    }

    /** 模型常把 JSON 包在 ```json ... ``` 裡或前後加說明文字，只取第一個 { 到最後一個 } */
    static String extractJson(String reply) {
        if (reply == null) {
            return "";
        }
        int start = reply.indexOf('{');
        int end = reply.lastIndexOf('}');
        if (start < 0 || end < start) {
            return reply;
        }
        return reply.substring(start, end + 1);
    }
}
