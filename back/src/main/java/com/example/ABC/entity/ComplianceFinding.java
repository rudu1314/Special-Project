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
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "compliance_findings")
@Data
@NoArgsConstructor
public class ComplianceFinding {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "copy_version_id", nullable = false)
    private CopyVersion copyVersion;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "rule_id", nullable = false)
    private ComplianceRule rule;

    // RULE / LLM
    @Column(nullable = false, length = 20)
    private String detector;

    @Column(name = "matched_text", columnDefinition = "TEXT")
    private String matchedText;
    
 // TITLE / BULLET / DESCRIPTION
    @Column(name = "field", nullable = false, length = 20)
    private String field;

    // 賣點索引，從 0 開始；非賣點問題為 null
    @Column(name = "bullet_index")
    private Integer bulletIndex;

    // 檢核當下的法規依據快照
    @Column(name = "legal_basis", columnDefinition = "TEXT")
    private String legalBasis;
    
    @Column(name = "start_pos")
    private Integer startPos;

    @Column(name = "end_pos")
    private Integer endPos;

    // HIGH / MEDIUM / HINT / ALLOW
    @Column(name = "risk_level", nullable = false, length = 20)
    private String riskLevel;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String reason;

    @Column(columnDefinition = "TEXT")
    private String suggestion;

    @Column(nullable = false)
    private Boolean resolved = false;
}
