package com.example.ABC.copycompliance.compliance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.example.ABC.copycompliance.common.exception.LlmBadResponseException;
import com.example.ABC.copycompliance.compliance.dto.LlmCheckResult;
import com.example.ABC.copycompliance.compliance.dto.LlmFinding;
import com.example.ABC.copycompliance.llm.LlmImage;
import com.example.ABC.copycompliance.llm.LlmJsonCaller;
import com.example.ABC.copycompliance.llm.LlmOptions;

/**
 * ComplianceSemanticChecker 的單元測試。
 * mock LlmJsonCaller，只測 checker 自己的邏輯：組 prompt、逐筆驗證、後端定位。
 * JSON 解析與重試行為在 LlmJsonCallerTest 測。
 */
@ExtendWith(MockitoExtension.class)
class ComplianceSemanticCheckerTest {

    @Mock
    private LlmJsonCaller llmJsonCaller;

    private ComplianceSemanticChecker checker;

    private final CopyText copy = new CopyText(
            "天然酵素飲",
            List.of("幫助排毒，身體更輕盈", "清爽酸甜，餐後一杯剛剛好"),
            "每天一杯，有助降血壓，適合忙碌的上班族。");

    @BeforeEach
    void setUp() {
        checker = new ComplianceSemanticChecker(llmJsonCaller);
    }

    @Test
    @DisplayName("正常回傳：位置由後端計算，欄位與風險等級正確轉換")
    void returnsFindingsWithBackendComputedPositions() {
        stubReturning(new LlmCheckResult(List.of(
                finding("BULLET", 0, "幫助排毒", "MEDIUM"),
                finding("DESCRIPTION", null, "有助降血壓", "HIGH"))));

        List<ComplianceFinding> findings = checker.check(copy, "法規摘要", List.of("規則一"));

        assertEquals(2, findings.size());

        ComplianceFinding bullet = findings.get(0);
        assertEquals(ComplianceField.BULLET, bullet.field());
        assertEquals(0, bullet.bulletIndex());
        assertEquals(0, bullet.start());
        assertEquals(4, bullet.end());
        assertEquals(RiskLevel.MEDIUM, bullet.riskLevel());

        ComplianceFinding description = findings.get(1);
        assertEquals(ComplianceField.DESCRIPTION, description.field());
        assertNull(description.bulletIndex());
        assertEquals(5, description.start());
        assertEquals(10, description.end());
        assertEquals(RiskLevel.HIGH, description.riskLevel());
    }

    @Test
    @DisplayName("模型編造的片段（原文不存在）被丟棄，合法的保留")
    void discardsFabricatedMatchedText() {
        stubReturning(new LlmCheckResult(List.of(
                finding("DESCRIPTION", null, "保證治癒高血壓", "HIGH"), // 原文沒有這句
                finding("DESCRIPTION", null, "有助降血壓", "HIGH"))));

        List<ComplianceFinding> findings = checker.check(copy, "法規摘要", List.of());

        assertEquals(1, findings.size());
        assertEquals("有助降血壓", findings.get(0).matchedText());
    }

    @Test
    @DisplayName("格式不完整的單筆被丟棄：未知 field/riskLevel、缺條文、bulletIndex 超出範圍")
    void discardsMalformedFindings() {
        stubReturning(new LlmCheckResult(List.of(
                finding("FOOTER", null, "有助降血壓", "HIGH"),                    // 未知欄位
                finding("DESCRIPTION", null, "有助降血壓", "CRITICAL"),           // 未知風險等級
                new LlmFinding("DESCRIPTION", null, "有助降血壓", "HIGH",
                        " ", "理由", "建議"),                                       // 沒有法規依據
                finding("BULLET", 99, "幫助排毒", "MEDIUM"),                       // 賣點索引不存在
                finding("BULLET", 0, "幫助排毒", "MEDIUM"))));                     // 唯一合法的一筆

        List<ComplianceFinding> findings = checker.check(copy, "法規摘要", List.of());

        assertEquals(1, findings.size());
        assertEquals("幫助排毒", findings.get(0).matchedText());
    }

    @Test
    @DisplayName("同一片段出現多次時依序定位到不同位置")
    void locatesRepeatedPhraseSequentially() {
        CopyText repeated = new CopyText("標題", List.of(), "有助降血壓，每天有助降血壓");
        stubReturning(new LlmCheckResult(List.of(
                finding("DESCRIPTION", null, "有助降血壓", "HIGH"),
                finding("DESCRIPTION", null, "有助降血壓", "HIGH"))));

        List<ComplianceFinding> findings = checker.check(repeated, "法規摘要", List.of());

        assertEquals(2, findings.size());
        assertEquals(0, findings.get(0).start());
        assertEquals(5, findings.get(0).end());
        assertEquals(8, findings.get(1).start());
        assertEquals(13, findings.get(1).end());
    }

    @Test
    @DisplayName("模型回傳空清單時回傳空結果（合規文案）")
    void returnsEmptyWhenNoFindings() {
        stubReturning(new LlmCheckResult(List.of()));

        assertTrue(checker.check(copy, "法規摘要", List.of()).isEmpty());
    }

    @Test
    @DisplayName("檢核用 temperature 0，prompt 含法規摘要、規則與欄位標記")
    void usesCheckOptionsAndBuildsPrompt() {
        stubReturning(new LlmCheckResult(List.of()));

        checker.check(copy, "一般食品不得宣稱醫療效能", List.of("不得暗示改善疾病"));

        ArgumentCaptor<String> userPrompt = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<LlmOptions> options = ArgumentCaptor.forClass(LlmOptions.class);
        verify(llmJsonCaller).call(anyString(), userPrompt.capture(), any(), options.capture(),
                eq(LlmCheckResult.class), any());

        assertEquals(0.0, options.getValue().temperature());
        String prompt = userPrompt.getValue();
        assertTrue(prompt.contains("【法規摘要】"));
        assertTrue(prompt.contains("一般食品不得宣稱醫療效能"));
        assertTrue(prompt.contains("【語意檢核規則】"));
        assertTrue(prompt.contains("不得暗示改善疾病"));
        assertTrue(prompt.contains("【待檢核文案】"));
        assertTrue(prompt.contains("TITLE: 天然酵素飲"));
        assertTrue(prompt.contains("BULLET[0]: 幫助排毒，身體更輕盈"));
        assertTrue(prompt.contains("BULLET[1]: 清爽酸甜，餐後一杯剛剛好"));
        assertTrue(prompt.contains("DESCRIPTION: 每天一杯，有助降血壓"));
    }

    @Test
    @DisplayName("LLM 呼叫失敗時例外往上拋，不吞掉（呼叫端負責降級）")
    void propagatesLlmFailure() {
        when(llmJsonCaller.call(anyString(), anyString(), any(), any(LlmOptions.class),
                eq(LlmCheckResult.class), any()))
                .thenThrow(new LlmBadResponseException("AI 回應格式錯誤，請再試一次"));

        assertThrows(LlmBadResponseException.class,
                () -> checker.check(copy, "法規摘要", List.of()));
    }

    @Test
    @DisplayName("商品圖風險保留：IMAGE 沒有文案欄位，不可被當格式不完整丟棄")
    void keepsImageFindings() {
        stubReturning(new LlmCheckResult(List.of(
                finding("IMAGE", null, "穩定血壓", "HIGH"),
                finding("IMAGE", null, "醫師推薦", "MEDIUM"),
                finding("DESCRIPTION", null, "有助降血壓", "HIGH"))));

        List<ComplianceFinding> findings = checker.check(copy, "法規摘要", List.of());

        assertEquals(3, findings.size());
        assertEquals(ComplianceField.IMAGE, findings.get(0).field());
        assertNull(findings.get(0).bulletIndex());
        assertEquals("穩定血壓", findings.get(0).matchedText());
        assertEquals(ComplianceField.IMAGE, findings.get(1).field());
        assertEquals("醫師推薦", findings.get(1).matchedText());
    }


    @Test
    @DisplayName("2026-12-29 log 回歸：賣點文字在描述欄、模型全標 BULLET[0]，兩筆保留並校正欄位")
    void keepsFindingsWhenModelMislabelsField() {
        CopyText descOnly = new CopyText("雙韻綠茶", List.of(),
                "身體輕盈到想原地轉圈，吃完大餐也能輕鬆走出餐廳。");
        stubReturning(new LlmCheckResult(List.of(
                new LlmFinding("BULLET", 0, "身體輕盈到想原地轉圈", "MEDIUM",
                        "準則第4條第3款", "暗示改變人體生理功能", "飲用後口感清爽。"),
                new LlmFinding("BULLET", 0, "吃完大餐也能輕鬆走出餐廳", "MEDIUM",
                        "準則第4條第3款", "暗示改變人體生理功能", "餐後飲用，提供清新口感。"))));

        List<ComplianceFinding> findings = checker.check(descOnly, "法規摘要", List.of());

        assertEquals(2, findings.size());
        assertEquals(ComplianceField.DESCRIPTION, findings.get(0).field());
        assertNull(findings.get(0).bulletIndex());
        assertEquals(0, findings.get(0).start());
        assertEquals(ComplianceField.DESCRIPTION, findings.get(1).field());
        assertTrue(findings.get(1).start() > findings.get(0).end());
    }

    @Test
    @DisplayName("bulletIndex 標錯時自動校正到正確賣點")
    void correctsWrongBulletIndex() {
        stubReturning(new LlmCheckResult(List.of(
                finding("BULLET", 0, "清爽酸甜", "HINT"))));

        List<ComplianceFinding> findings = checker.check(copy, "法規摘要", List.of());

        assertEquals(1, findings.size());
        assertEquals(1, findings.get(0).bulletIndex());
    }

    @Test
    @DisplayName("附商品圖：同一次呼叫回傳圖上轉錄文字，保留換行，findings 不受影響")
    void returnsImageTextWithFindings() {
        stubReturning(new LlmCheckResult(List.of(
                finding("IMAGE", null, "穩定血壓", "HIGH")),
                "台南青仁黑豆茶\n穩定血壓\n無咖啡因"));

        ComplianceSemanticChecker.SemanticCheckOutcome outcome = checker.checkWithImageText(
                copy, "法規摘要", List.of(), new LlmImage(new byte[]{1, 2, 3}, "image/png"));

        assertEquals("台南青仁黑豆茶\n穩定血壓\n無咖啡因", outcome.imageText());
        assertEquals(1, outcome.findings().size());
        assertEquals(ComplianceField.IMAGE, outcome.findings().get(0).field());
    }

    @Test
    @DisplayName("附商品圖但圖上無文字（模型回空字串或沒回）：imageText 為空字串")
    void returnsEmptyImageTextWhenNoTextOnImage() {
        stubReturning(new LlmCheckResult(List.of(), null));

        ComplianceSemanticChecker.SemanticCheckOutcome outcome = checker.checkWithImageText(
                copy, "法規摘要", List.of(), new LlmImage(new byte[]{1}, "image/png"));

        assertEquals("", outcome.imageText());
        assertTrue(outcome.findings().isEmpty());
    }

    @Test
    @DisplayName("沒附商品圖：imageText 為 null，不顯示圖上文字區塊")
    void returnsNullImageTextWithoutImage() {
        stubReturning(new LlmCheckResult(List.of(), "模型不該回的文字"));

        ComplianceSemanticChecker.SemanticCheckOutcome outcome =
                checker.checkWithImageText(copy, "法規摘要", List.of(), null);

        assertNull(outcome.imageText());
    }

    private void stubReturning(LlmCheckResult result) {
        when(llmJsonCaller.call(anyString(), anyString(), any(), any(LlmOptions.class),
                eq(LlmCheckResult.class), any())).thenReturn(result);
    }

    private static LlmFinding finding(String field, Integer bulletIndex, String matchedText, String riskLevel) {
        return new LlmFinding(field, bulletIndex, matchedText, riskLevel,
                "準則第 5 條第 1 款", "涉及醫療效能宣稱", "改為描述風味或食用情境");
    }
}
