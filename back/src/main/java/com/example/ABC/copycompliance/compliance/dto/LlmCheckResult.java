package com.example.ABC.copycompliance.compliance.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * LLM 語意檢核的原始回傳格式（尚未驗證）。
 * 用物件包住清單，因為 LlmJsonCaller.extractJson 只處理 {...}，不支援直接回傳陣列。
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record LlmCheckResult(List<LlmFinding> findings) {
}
