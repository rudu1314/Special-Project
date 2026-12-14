package com.example.ABC.controller;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.example.ABC.entity.ComplianceRule;
import com.example.ABC.service.ComplianceRuleService;
import com.example.ABC.vo.AppResponse;

@RestController
@RequestMapping("/api/v1")
public class ComplianceRuleController {
	@Autowired ComplianceRuleService complianceService;
	
	// 規則查詢與維護
	@GetMapping("/rules")
	public AppResponse<List<ComplianceRule>> getRules(
			@RequestParam(name="id", required=false) Long categoryId, 
			@RequestParam(name="enabled", required=false) Boolean enabled){
		
		List<ComplianceRule> rules = complianceService.getRules(categoryId, enabled);
		return AppResponse.success(rules);
	}
	
}
