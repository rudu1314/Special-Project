package com.example.ABC.copycompliance.compliance.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * LLM 語意檢核的原始回傳格式（尚未驗證）。
 * imageText 是附商品圖時模型同一次呼叫逐字轉錄的圖上文字（保留換行）；
 * 圖上沒有文字時為空字串，沒附圖時為 null 或省略。
 * 用物件包住清單，因為 LlmJsonCaller.extractJson 只處理 {...}，不支援直接回傳陣列。
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record LlmCheckResult(List<LlmFinding> findings, String imageText) {

    /** 相容既有測試與純文字檢核：沒有商品圖時 imageText 為 null。 */
    public LlmCheckResult(List<LlmFinding> findings) {
        this(findings, null);
    }
}
