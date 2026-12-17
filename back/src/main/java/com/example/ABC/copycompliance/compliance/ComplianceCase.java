package com.example.ABC.copycompliance.compliance;

import com.example.ABC.entity.Category;
import com.example.ABC.copycompliance.law.LawArticleEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** 經人工確認後才供 LLM 參考的案例；未審核內容不會送進檢核提示。 */
@Entity
@Table(name = "compliance_cases")
public class ComplianceCase {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "law_article_id")
    private LawArticleEntity lawArticle;

    @Column(name = "case_title", nullable = false, length = 200)
    private String caseTitle;

    @Column(name = "scenario", nullable = false, columnDefinition = "TEXT")
    private String scenario;

    @Column(name = "matched_text", columnDefinition = "TEXT")
    private String matchedText;

    @Column(name = "risk_level", nullable = false, length = 20)
    private String riskLevel;

    @Column(name = "legal_basis", columnDefinition = "TEXT")
    private String legalBasis;

    @Column(columnDefinition = "TEXT")
    private String reason;

    @Column(name = "safe_rewrite", columnDefinition = "TEXT")
    private String safeRewrite;

    @Column(name = "source_name", length = 300)
    private String sourceName;

    @Column(name = "source_url", length = 1000)
    private String sourceUrl;

    @Column(nullable = false)
    private Boolean reviewed = false;

    @Column(nullable = false)
    private Boolean enabled = true;

    public Long getId() { return id; }
    public Category getCategory() { return category; }
    public LawArticleEntity getLawArticle() { return lawArticle; }
    public String getCaseTitle() { return caseTitle; }
    public String getScenario() { return scenario; }
    public String getMatchedText() { return matchedText; }
    public String getRiskLevel() { return riskLevel; }
    public String getLegalBasis() { return legalBasis; }
    public String getReason() { return reason; }
    public String getSafeRewrite() { return safeRewrite; }
    public String getSourceName() { return sourceName; }
    public String getSourceUrl() { return sourceUrl; }
}
