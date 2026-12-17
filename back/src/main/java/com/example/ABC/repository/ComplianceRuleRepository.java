package com.example.ABC.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.ABC.entity.ComplianceRule;

public interface ComplianceRuleRepository
        extends JpaRepository<ComplianceRule, Long> {

    List<ComplianceRule> findByEnabledTrue();

    List<ComplianceRule> findByEnabledTrueOrderByIdAsc();

    List<ComplianceRule> findByEnabledTrueAndRiskLevel(String riskLevel);

    List<ComplianceRule> findByEnabledTrueAndCategoryId(Long categoryId);
}