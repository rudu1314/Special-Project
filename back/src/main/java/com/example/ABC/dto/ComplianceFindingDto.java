package com.example.ABC.dto;

public record ComplianceFindingDto(
		String matchedText,
		Integer start, Integer end,
		String riskLevel,
		String legalBasis,
		String reason,
		String suggestion
) {}
