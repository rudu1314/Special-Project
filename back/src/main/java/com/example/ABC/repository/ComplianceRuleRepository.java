package com.example.ABC.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.ABC.entity.ComplianceRule;

public interface ComplianceRuleRepository extends JpaRepository<ComplianceRule, Long>{
	
	// 檢查 RuleCode 是否已存在或是有衝突用
	boolean existsByRuleCode(String ruleCode);
	boolean existsByRuleCodeAndIdNot(String ruleCode, Long id);
	
	// Select
	Optional<ComplianceRule> findByRuleCode(String ruleCode);
	
	// Select by cateoryId and enabled
	@Query("SELECT r FROM ComplianceRule r WHERE"
			+ "(:categoryId IS NULL OR r.category.id = :categoryId) AND"
			+ "(:enabled IS NULL OR r.enabled = :enabled)")
	List<ComplianceRule> findByFilter(
			@Param("categoryId") Long categoryId,
			@Param("enabled") Boolean enabled);
	
}
