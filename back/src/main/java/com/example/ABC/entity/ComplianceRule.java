package com.example.ABC.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "compliance_rules", uniqueConstraints = {
    @UniqueConstraint(name = "uk_compliance_rules_code", columnNames = "rule_code")
})
@Data
@NoArgsConstructor
public class ComplianceRule {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "rule_code", nullable = false, length = 50)
    private String ruleCode;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

    // KEYWORD / REGEX / SEMANTIC
    @Column(name = "match_type", nullable = false, length = 20)
    private String matchType;

    @Column(columnDefinition = "TEXT")
    private String pattern;

    // HIGH / MEDIUM / HINT / ALLOW
    @Column(name = "risk_level", nullable = false, length = 20)
    private String riskLevel;

    @Column(name = "legal_basis", nullable = false, columnDefinition = "TEXT")
    private String legalBasis;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String reason;

    @Column(columnDefinition = "TEXT")
    private String suggestion;

    @Column(nullable = false)
    private Boolean enabled = true;
}
