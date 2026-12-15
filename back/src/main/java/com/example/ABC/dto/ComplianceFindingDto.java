package com.example.ABC.dto;

/** 用來輸出檢核結果中包含哪個段落包含潛在風險<br>
 *
 * (start, end)代表包含潛在風險字串的位置
 */
public record ComplianceFindingDto(
		String matchedText,
		Integer start, Integer end,
		String riskLevel,
		String legalBasis,
		String reason,
		String suggestion
) {}
