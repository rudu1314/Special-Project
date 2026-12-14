package com.example.ABC.copycompliance.common.exception;

/**
 * LLM 服務速率限制或額度不足（供應商回 HTTP 429 / 402，對應回前端 503）。
 */
public class LlmRateLimitedException extends RuntimeException {

    public LlmRateLimitedException(String message) {
        super(message);
    }
}
