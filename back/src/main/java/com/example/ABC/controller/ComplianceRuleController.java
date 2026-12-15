package com.example.ABC.controller;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.example.ABC.dto.ComplianceRuleResponse;
import com.example.ABC.service.ComplianceRuleService;
import com.example.ABC.vo.AppResponse;

@RestController
@RequestMapping("/api/v1")
public class ComplianceRuleController {
	@Autowired ComplianceRuleService complianceService;
	
	// 規則查詢與維護
	@GetMapping("/rules")
	public AppResponse<List<ComplianceRuleResponse>> getRules(
			@RequestParam(name="id", required=false) Long categoryId, 
			@RequestParam(name="enabled", required=false) Boolean enabled){
		
		return complianceService.getRulesByFilter(categoryId, enabled);
	}
	
	// TODO: 規則新增
	// TODO: 規則編輯
	// TODO: 規則停用/啟用
	
	
	
}
