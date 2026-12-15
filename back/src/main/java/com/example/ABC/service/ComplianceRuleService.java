package com.example.ABC.service;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.ABC.dto.ComplianceRuleResponse;
import com.example.ABC.entity.ComplianceRule;
import com.example.ABC.repository.ComplianceRuleRepository;
import com.example.ABC.vo.AppResponse;

@Service
public class ComplianceRuleService {
	@Autowired ComplianceRuleRepository complianceRuleRepository;
	
	// 轉換 Response DTO 的方法
	
//	private ComplianceRuleResponse convertToDto(ComplianceRule rule) {
//		ComplianceRuleResponse rsp = 
//				new ComplianceRuleResponse(
//						);
//		
//		
//		return rsp;
//	}
	
	/** 根據 categoryId 以及 enabled 的查詢功能<br> 
	 * 參數為 null 時代表不對該參數篩選，皆為空值等於 findAll*/
	@Transactional(readOnly = true)
	public AppResponse<List<ComplianceRule>> getRulesByFilter(Long categoryId, Boolean enabled){
		List<ComplianceRule> rules = complianceRuleRepository.findByFilter(categoryId, enabled);
		
		return AppResponse.success(rules);
	}
	
	// TODO: 新增 rule 的功能
	
	// TODO: 更改 enabled 的功能
//	@Transactional
//	public AppResponse<ComplianceRuleResponse>
	
	// TODO: 編輯功能
	
}
