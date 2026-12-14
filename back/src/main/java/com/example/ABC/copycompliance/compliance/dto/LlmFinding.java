package com.example.ABC.copycompliance.compliance.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * LLM 回傳的單筆發現（尚未驗證）。
 *
 * field / riskLevel 刻意先用 String 接，不直接用 enum：
 * LlmJsonCaller 的驗證是全有全無（一筆壞掉就整批重試），
 * 但 FR-04 要求單筆驗證不過只丟棄該筆，所以 enum 轉換留到後處理逐筆做。
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record LlmFinding(
        String field,
        Integer bulletIndex,
        String matchedText,
        String riskLevel,
        String legalBasis,
        String reason,
        String suggestion) {
}
