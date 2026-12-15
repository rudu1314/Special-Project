package com.example.ABC.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** 編輯規則的 request dto */
public record UpdateComplianceRuleRequest(
		@NotBlank String ruleCode,
		@NotNull Long categoryId,
		@NotBlank String matchType,
		String pattern,
		@NotBlank String riskLevel,
		@NotBlank String legalBasis,
		@NotBlank String reason,
		String suggestion,
		@NotBlank Boolean enabled
		) {}
