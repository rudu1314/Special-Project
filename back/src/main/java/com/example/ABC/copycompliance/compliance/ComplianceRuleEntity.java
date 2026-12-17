package com.example.ABC.copycompliance.compliance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * FR-04 法規檢核規則（MySQL 資料表 compliance_rules）。
 *
 * 129 條種子規則由 back/db/fr04-compliance-rules-mysql.sql 匯入，
 * 欄位與原本的 food-compliance-rules.csv 一一對應。
 * 之後要改風險等級、法規依據或停用某條規則，直接改資料表即可，
 * 不用改程式、不用重新部署（檢核時即時查詢）。
 */
@Entity
@Table(name = "compliance_rules")
public class ComplianceRuleEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "rule_code", nullable = false, unique = true, length = 50)
    private String ruleCode;

    @Column(name = "category", nullable = false, length = 50)
    private String category;

    /** KEYWORD / REGEX / SEMANTIC */
    @Column(name = "match_type", nullable = false, length = 20)
    private String matchType;

    @Column(name = "pattern_text", nullable = false, columnDefinition = "TEXT")
    private String pattern;

    /** HIGH / MEDIUM / HINT / ALLOW */
    @Column(name = "risk_level", nullable = false, length = 20)
    private String riskLevel;

    @Column(name = "legal_basis", nullable = false, length = 200)
    private String legalBasis;

    @Column(name = "reason", nullable = false, columnDefinition = "TEXT")
    private String reason;

    @Column(name = "suggestion", columnDefinition = "TEXT")
    private String suggestion;

    @Column(name = "enabled", nullable = false)
    private boolean enabled = true;

    public ComplianceRuleEntity() {
    }

    public ComplianceRuleEntity(String ruleCode, String category, String matchType, String pattern,
                                String riskLevel, String legalBasis, String reason,
                                String suggestion, boolean enabled) {
        this.ruleCode = ruleCode;
        this.category = category;
        this.matchType = matchType;
        this.pattern = pattern;
        this.riskLevel = riskLevel;
        this.legalBasis = legalBasis;
        this.reason = reason;
        this.suggestion = suggestion;
        this.enabled = enabled;
    }

    public Long getId() {
        return id;
    }

    public String getRuleCode() {
        return ruleCode;
    }

    public String getCategory() {
        return category;
    }

    public String getMatchType() {
        return matchType;
    }

    public String getPattern() {
        return pattern;
    }

    public String getRiskLevel() {
        return riskLevel;
    }

    public String getLegalBasis() {
        return legalBasis;
    }

    public String getReason() {
        return reason;
    }

    public String getSuggestion() {
        return suggestion;
    }

    public boolean isEnabled() {
        return enabled;
    }
}
