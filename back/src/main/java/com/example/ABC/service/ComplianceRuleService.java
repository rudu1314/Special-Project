package com.example.ABC.service;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.ABC.dto.ComplianceCheckResponse;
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
	
	@Transactional(readOnly = true)
	public List<ComplianceRule> getRules(Long categoryId, Boolean enabled){
		// 依序根據不同的檢索條件來搜尋法規規則
		// 這裡不直接回傳 AppResponse，包裝資料進 AppResponse 的工作移至 Controller
		if(categoryId != null && enabled != null) {
			return complianceRuleRepository.
					findByCategory_IdAndEnabled(categoryId, enabled);
		}
		
		if(categoryId != null) {			
			return complianceRuleRepository.
					findByCategory_Id(categoryId);
		}
	
		if(enabled != null) {
			return complianceRuleRepository.
					findByEnabled(enabled);
		}
		
		return complianceRuleRepository.findAll();
	}
}
