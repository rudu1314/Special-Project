package com.example.ABC.copycompliance.llm;

import java.util.Base64;

/**
 * 要給 LLM 看的一張圖片。
 * OpenAI 相容 API 接受「data URL」：把圖片轉成 base64 文字，前面加上 data:類型;base64,
 */
public record LlmImage(byte[] data, String contentType) {

    public String toDataUrl() {
        return "data:" + contentType + ";base64," + Base64.getEncoder().encodeToString(data);
    }
}
