package com.example.ABC.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.ABC.entity.ComplianceRule;

public interface ComplianceRuleRepository extends JpaRepository<ComplianceRule, Long>{
	
	// 檢查 RuleCode 是否已存在或是有衝突用
	boolean existsByRuleCode(String ruleCode);
	boolean existsByRuleCodeAndIdNot(String ruleCode, Long id);
	
	// Select
	Optional<ComplianceRule> findByRuleCode(String ruleCode);
	
	List<ComplianceRule> findByCategory_Id(Long categoryId);
	
	List<ComplianceRule> findByEnabled(Boolean enabled);
	
	List<ComplianceRule> findByCategory_IdAndEnabled(
			Long categoryId, Boolean enabled);
	
	
}
