package com.example.ABC.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record CreateComplianceRuleRequest(
		@NotBlank String ruleCode,
		@NotNull Long categoryId,
		
		@NotBlank 
		@Pattern(regexp="KEYWORD|REGEX|SEMANTIC",
				 message="matchType 只能是 KEYWORD、REGEX、SEMANTIC 其中一個")
		String matchType,
		
		String pattern,
		
		@NotBlank 
		@Pattern(regexp="ALLOW|HINT|MEDIUM|HIGH",
		 		 message="riskLevel 只能是 ALLOW、HINT、MEDIUM、HIGH 其中一個")		
		String riskLevel,
		
		@NotBlank String legalBasis,
		@NotBlank String reason,
		String suggestion) {}
