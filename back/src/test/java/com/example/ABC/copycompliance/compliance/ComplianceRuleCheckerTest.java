package com.example.ABC.copycompliance.compliance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ComplianceRuleCheckerTest {

    // 規則正式來源是 MySQL compliance_rules；單元測試直接給等值的小型規則清單，不連資料庫。
    private final ComplianceRuleChecker checker = new ComplianceRuleChecker(List.of(
            new ComplianceRuleChecker.Rule("FD-MED-001", "KEYWORD", "降血壓", "HIGH",
                    "準則第5條第1款", "涉及預防、改善、減輕或治療疾病或症狀，屬醫療效能宣稱",
                    "刪除療效宣稱，改為描述風味、成分或食用情境"),
            new ComplianceRuleChecker.Rule("FD-MED-002", "KEYWORD", "有助降血壓", "HIGH",
                    "準則第5條第1款", "涉及預防、改善、減輕或治療疾病或症狀，屬醫療效能宣稱",
                    "刪除療效宣稱，改為描述風味、成分或食用情境"),
            new ComplianceRuleChecker.Rule("FD-MED-047", "KEYWORD", "溫腎", "HIGH",
                    "準則第5條第3款", "涉及中藥材效能，屬醫療效能宣稱",
                    "刪除中藥材效能宣稱，改為描述成分、風味或食用情境"),
            new ComplianceRuleChecker.Rule("FD-EXG-027", "REGEX",
                    "(部授食字|衛署食字|署授衛食字|FDA.字)第[0-9○◯◎]+號", "MEDIUM",
                    "準則第4條第4款",
                    "引用機關公文書字號或類似意義詞句；依法令規定應標示之核准字號不在此限，請人工確認",
                    "若非依法應標示之核准字號，請刪除"),
            new ComplianceRuleChecker.Rule("FD-ALLOW-002", "KEYWORD", "幫助消化", "ALLOW",
                    "準則第4條附件一", "通常可使用之詞句，不認定為涉及不實、誇張或易生誤解", ""),
            new ComplianceRuleChecker.Rule("FD-ALLOW-005", "KEYWORD", "使排便順暢", "ALLOW",
                    "準則第4條附件一", "通常可使用之詞句，不認定為涉及不實、誇張或易生誤解", "")));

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

    @Test
    @DisplayName("商品圖不同風險不互相去重，同文案才去重")
    void deduplicateKeepsDistinctImageFindings() {
        List<ComplianceFinding> findings = ComplianceRuleChecker.deduplicate(List.of(
                new ComplianceFinding(ComplianceField.IMAGE, null, "穩定血壓", 0, 4,
                        RiskLevel.HIGH, "準則第5條", "醫療效能", "移除圖上文字"),
                new ComplianceFinding(ComplianceField.IMAGE, null, "醫師推薦", 0, 4,
                        RiskLevel.MEDIUM, "準則第4條", "醫事人員推薦", "移除圖上文字"),
                new ComplianceFinding(ComplianceField.IMAGE, null, "穩定血壓", 0, 4,
                        RiskLevel.HIGH, "準則第5條", "醫療效能", "移除圖上文字")));

        assertEquals(2, findings.size());
        assertTrue(findings.stream().anyMatch(f -> f.matchedText().equals("穩定血壓")));
        assertTrue(findings.stream().anyMatch(f -> f.matchedText().equals("醫師推薦")));
    }

    @Test
    @DisplayName("資料庫沒有啟用規則時明確報錯，不全部放行")
    void failsWhenNoRulesLoaded() {
        ComplianceRuleChecker empty = new ComplianceRuleChecker(List.of());
        assertThrows(IllegalStateException.class,
                () -> empty.check(new CopyText("酵素飲", List.of(), "清爽酸甜。")));
    }
}
