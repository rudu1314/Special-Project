package com.example.ABC.service;

import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.ABC.entity.ComplianceRule;
import com.example.ABC.repository.ComplianceRuleRepository;

@Service
public class ComplianceRuleService {
	@Autowired ComplianceRuleRepository complianceRuleRepository;
	
	
	@Transactional(readOnly = true)
	List<ComplianceRule> getRules(Long categoryId, Boolean enable){
		List<ComplianceRule> rules = new ArrayList<>();
		
		
		
		return rules;
	}
}
