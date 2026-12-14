package com.example.ABC.service;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.ABC.entity.ComplianceRule;
import com.example.ABC.repository.ComplianceRuleRepository;
import com.example.ABC.vo.AppResponse;

@Service
public class ComplianceRuleService {
	@Autowired ComplianceRuleRepository complianceRuleRepository;
	
//	private ComplianceCheckResponse convertToDto(ComplianceRule rule) {
//		ComplianceCheckResponse rsp = new ComplianceCheckResponse()
//				
//		
//		return rsp;
//	}
	
	// 根據 categoryId 以及 enabled 的查詢功能
	@Transactional(readOnly = true)
	public AppResponse<List<ComplianceRule>> getRulesByFilter(Long categoryId, Boolean enabled){
		List<ComplianceRule> rules = complianceRuleRepository.findByFilter(categoryId, enabled);
		
		return AppResponse.success(rules);
	}
	
//	@Transactional
//	public AppResponse<>
}
