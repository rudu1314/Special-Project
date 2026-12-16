package com.example.ABC.service;

import java.util.List;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.ABC.dto.ComplianceRuleResponse;
import com.example.ABC.entity.ComplianceRule;
import com.example.ABC.exception.BizException;
import com.example.ABC.repository.ComplianceRuleRepository;
import com.example.ABC.vo.AppResponse;
import com.example.ABC.vo.RspCode;

@Service
public class ComplianceRuleService {
	@Autowired ComplianceRuleRepository complianceRuleRepository;
	
	// 轉換 Response DTO 的方法
	
	private ComplianceRuleResponse ToResponse(ComplianceRule rule) {
	    return new ComplianceRuleResponse(
	            rule.getId(),
	            rule.getRuleCode(),
	            rule.getCategory().getId(),
	            rule.getMatchType(),
	            rule.getPattern(),
	            rule.getRiskLevel(),
	            rule.getLegalBasis(),
	            rule.getReason(),
	            rule.getSuggestion(),
	            rule.getEnabled()
	        );
	}
	
	/** 根據 categoryId 以及 enabled 的查詢功能<br> 
	 * 參數為 null 時代表不對該參數篩選，皆為空值等於 findAll*/
	@Transactional(readOnly = true)
	public AppResponse<List<ComplianceRuleResponse>> getRulesByFilter(Long categoryId, Boolean enabled){
		List<ComplianceRule> rules = complianceRuleRepository.findByFilter(categoryId, enabled);
		
		return AppResponse.success(rules.stream().map(rule -> {
			ComplianceRuleResponse rsp = ToResponse(rule);
			return rsp;
		}).collect(Collectors.toList()));
	}
	
	// TODO: 新增 rule 的功能
	
	// TODO: 更改 enabled 的功能
	@Transactional
	public AppResponse<ComplianceRuleResponse> updateRuleEnabled(
			Long id, Boolean enabled){
		ComplianceRule rule = complianceRuleRepository.findById(id).
				orElseThrow(() -> new BizException(RspCode.NOT_FOUND, "ComplianceRule not found: " + id));
		
		rule.setEnabled(enabled);
		ComplianceRule savedRule = complianceRuleRepository.save(rule);
		
		return AppResponse.success(ToResponse(savedRule));
	}
	
	// TODO: 編輯功能
	
}
