package com.example.ABC.copycompliance.common.exception;

/**
 * LLM 呼叫失敗或回應格式錯誤（對應 HTTP 502）。
 * 連線失敗、逾時、回應沒有內容、JSON 解析或驗證兩次都失敗時丟出。
 */
public class LlmBadResponseException extends RuntimeException {

    public LlmBadResponseException(String message) {
        super(message);
    }
}
