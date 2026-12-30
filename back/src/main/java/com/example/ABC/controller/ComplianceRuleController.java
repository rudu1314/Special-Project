package com.example.ABC.controller;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.example.ABC.dto.ComplianceRuleResponse;
import com.example.ABC.dto.CreateComplianceRuleRequest;
import com.example.ABC.dto.UpdateComplianceRuleRequest;
import com.example.ABC.dto.UpdateRuleEnabledResquest;
import com.example.ABC.service.ComplianceRuleService;
import com.example.ABC.vo.AppResponse;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1")
public class ComplianceRuleController {
	@Autowired ComplianceRuleService complianceService;
	
	// 規則查詢與維護
	/** 查詢規則 */
	@GetMapping("/rules")
	public AppResponse<List<ComplianceRuleResponse>> getRules(
			@RequestParam(name="categoryId", required=false) Long categoryId, 
			@RequestParam(name="enabled", required=false) Boolean enabled){
		
		return complianceService.getRulesByFilter(categoryId, enabled);
	}
	
	/** 規則新增 */
	@PostMapping("/rules")
	public AppResponse<ComplianceRuleResponse> createRule(
			@Valid @RequestBody CreateComplianceRuleRequest request){
		return complianceService.createRule(request);
	}
	
	/** 批次新增規則*/
	@PostMapping("/rules/batch")
	public AppResponse<List<ComplianceRuleResponse>> createRules(
	        @Valid @RequestBody List<@Valid CreateComplianceRuleRequest> requests) {
	    return complianceService.createRules(requests);
	}
	
	/** 規則編輯 */
	@PutMapping("/rules")
	public AppResponse<ComplianceRuleResponse> updateRule(
			@RequestParam(name="id", required=true) Long id,
			@Valid @RequestBody UpdateComplianceRuleRequest request){
		
		return complianceService.updateRule(id, request);
	}
	
	/** 規則停用/啟用（只更動 enabled 故用 patch */
	@PatchMapping("/rules")
	public AppResponse<ComplianceRuleResponse> updateRuleEnabled(
	        @RequestParam(name="id", required=true) Long id,
	        @Valid @RequestBody UpdateRuleEnabledResquest request) {
	    return complianceService.updateRuleEnabled(id, request.enabled());
	}
	
	
	
}
