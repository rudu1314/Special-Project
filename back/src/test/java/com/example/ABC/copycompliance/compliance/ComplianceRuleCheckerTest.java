package com.example.ABC.copycompliance.compliance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ComplianceRuleCheckerTest {

    private final ComplianceRuleChecker checker = new ComplianceRuleChecker();

    @Test
    @DisplayName("Q&A 醫療效能例句降血壓判 HIGH 且位置正確")
    void flagsMedicalClaim() {
        List<ComplianceFinding> findings = checker.check(
                new CopyText("天然酵素飲", List.of(), "每天一杯，有助降血壓，適合忙碌的上班族。"));
        assertEquals(1, findings.size());
        assertEquals("有助降血壓", findings.get(0).matchedText());
        assertEquals(RiskLevel.HIGH, findings.get(0).riskLevel());
        assertEquals(5, findings.get(0).start());
    }

    @Test
    @DisplayName("Q&A 新增中藥材效能詞句可被規則層抓到")
    void flagsTcmClaimFromQa() {
        List<ComplianceFinding> findings = checker.check(
                new CopyText("養生飲", List.of("溫腎滋腎，日常保養"), "清爽好喝。"));
        assertTrue(findings.stream().anyMatch(f -> f.matchedText().equals("溫腎")
                && f.riskLevel() == RiskLevel.HIGH));
    }

    @Test
    @DisplayName("附件一通常可使用詞句不產生 finding")
    void allowsAttachmentOnePhrase() {
        List<ComplianceFinding> findings = checker.check(
                new CopyText("酵素飲", List.of("幫助消化，使排便順暢"), "清爽酸甜。"));
        assertTrue(findings.isEmpty());
    }

    @Test
    @DisplayName("公文書字號判 MEDIUM 供人工確認")
    void flagsOfficialDocumentNumber() {
        List<ComplianceFinding> findings = checker.check(
                new CopyText("酵素飲", List.of(), "衛署食字第1234567890號許可。"));
        assertTrue(findings.stream().anyMatch(f -> f.riskLevel() == RiskLevel.MEDIUM));
    }
}
