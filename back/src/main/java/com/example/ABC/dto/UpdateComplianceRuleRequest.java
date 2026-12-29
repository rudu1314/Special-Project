package com.example.ABC.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/** 編輯規則的 request dto */
public record UpdateComplianceRuleRequest(
		@NotBlank String ruleCode,
		@NotNull Long categoryId,
		
		@NotBlank 
		@Pattern(regexp="(?i:KEYWORD|REGEX|SEMANTIC)",
				message="matchType 只能是 KEYWORD、REGEX、SEMANTIC 其中一個")
		String matchType,
		
		String pattern,
		
		@NotBlank 
		@Pattern(regexp="ALLOW|HINT|MEDIUM|HIGH",
				message="riskLevel 只能是 ALLOW、HINT、MEDIUM、HIGH 其中一個")
		String riskLevel,
		
		@NotBlank String legalBasis,
		@NotBlank String reason,
		String suggestion,
		@NotNull Boolean enabled
		) {}
