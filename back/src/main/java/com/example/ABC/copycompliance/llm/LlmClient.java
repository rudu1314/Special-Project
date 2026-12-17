package com.example.ABC.copycompliance.llm;

/**
 * 所有 LLM 呼叫的唯一入口（SPEC 第 5.3 節）。
 * Service 只依賴這個介面，不直接用 HTTP client；測試時用 Mockito 換成假的實作。
 */
public interface LlmClient {

    /**
     * @return 模型回覆的文字（應該是 JSON，由呼叫端解析與驗證）
     * @throws com.example.ABC.copycompliance.common.exception.LlmRateLimitedException 額度或速率限制（HTTP 429）
     * @throws com.example.ABC.copycompliance.common.exception.LlmBadResponseException 連線失敗、逾時或回應格式錯誤
     */
    String chat(String systemPrompt, String userPrompt, LlmOptions options);

    /**
     * 帶一張圖片呼叫「看得懂圖片」的模型（vision model），例外與 chat 相同。
     *
     * @return 模型回覆的文字（應該是 JSON，由呼叫端解析與驗證）
     */
    String chatWithImage(String systemPrompt, String userPrompt, LlmImage image, LlmOptions options);

    /** 目前使用的模型名稱，會記錄在文案版本上 */
    String modelName();
}
