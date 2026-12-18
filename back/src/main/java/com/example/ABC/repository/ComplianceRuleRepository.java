package com.example.ABC.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.ABC.entity.ComplianceRule;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.ABC.entity.ComplianceRule;

public interface ComplianceRuleRepository
        extends JpaRepository<ComplianceRule, Long> {

    List<ComplianceRule> findByEnabledTrue();

    List<ComplianceRule> findByEnabledTrueOrderByIdAsc();

    List<ComplianceRule> findByEnabledTrueAndRiskLevel(String riskLevel);

    List<ComplianceRule> findByEnabledTrueAndCategoryId(Long categoryId);
   

    /** 依所選品類載入啟用規則，避免其他品類的詞句誤觸。 */
    List<ComplianceRule> findByCategory_IdAndEnabledTrueOrderByIdAsc(Long categoryId);

    long countByCategory_IdAndEnabledTrue(Long categoryId);
}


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
