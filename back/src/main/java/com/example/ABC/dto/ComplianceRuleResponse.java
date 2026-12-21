package com.example.ABC.dto;

/** 
 * 提供 API 做回傳查詢、編輯以及停用結果
 * */
public record ComplianceRuleResponse(
	    Long id,
	    String ruleCode,
	    Long categoryId,
	    String matchType,
	    String pattern,
	    String riskLevel,
	    String legalBasis,
	    String reason,
	    String suggestion,
	    Boolean enabled
	) {}