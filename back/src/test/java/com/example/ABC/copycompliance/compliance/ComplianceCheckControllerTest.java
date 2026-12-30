package com.example.ABC.copycompliance.compliance;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.example.ABC.copycompliance.common.exception.LlmBadResponseException;

/**
 * 測試用檢核 API 的單元測試（mock 語意檢核層，不啟動 Spring context）。
 */
@ExtendWith(MockitoExtension.class)
class ComplianceCheckControllerTest {

    @Mock
    private ComplianceSemanticChecker semanticChecker;

    @Mock
    private ComplianceRuleChecker ruleChecker;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        lenient().when(ruleChecker.check(any(CopyText.class))).thenReturn(List.of());
        lenient().when(ruleChecker.semanticRules()).thenReturn(List.of());
        mockMvc = MockMvcBuilders
                .standaloneSetup(new ComplianceCheckController(semanticChecker, ruleChecker))
                .build();
    }

    @Test
    @DisplayName("有高風險 finding 時 hasIssues=true 且不可送審")
    void returnsIssuesAndBlocksSubmission() throws Exception {
        when(semanticChecker.checkWithImageText(any(CopyText.class), anyString(), anyList(), any()))
                .thenReturn(new ComplianceSemanticChecker.SemanticCheckOutcome(List.of(new ComplianceFinding(
                        ComplianceField.DESCRIPTION, null, "有助降血壓", 5, 10,
                        RiskLevel.HIGH, "準則第 5 條第 1 款", "涉及醫療效能宣稱", "改為描述風味")), null));

        mockMvc.perform(post("/api/v1/compliance/check")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"天然酵素飲","bullets":[],
                                 "description":"每天一杯，有助降血壓，適合忙碌的上班族。"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasIssues").value(true))
                .andExpect(jsonPath("$.submittable").value(false))
                .andExpect(jsonPath("$.summary.high").value(1))
                .andExpect(jsonPath("$.findings[0].matchedText").value("有助降血壓"))
                .andExpect(jsonPath("$.findings[0].start").value(5));
    }

    @Test
    @DisplayName("沒有 finding 時 hasIssues=false 且可以送審")
    void returnsCleanWhenNoFindings() throws Exception {
        when(semanticChecker.checkWithImageText(any(CopyText.class), anyString(), anyList(), any()))
                .thenReturn(new ComplianceSemanticChecker.SemanticCheckOutcome(List.of(), null));

        mockMvc.perform(post("/api/v1/compliance/check")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"天然酵素飲","bullets":["清爽酸甜"],
                                 "description":"以新鮮水果低溫發酵製成。"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasIssues").value(false))
                .andExpect(jsonPath("$.submittable").value(true));
    }

    @Test
    @DisplayName("附商品圖檢核：回應帶 imageText 圖上轉錄文字")
    void returnsImageTextWhenImageAttached() throws Exception {
        when(semanticChecker.checkWithImageText(any(CopyText.class), anyString(), anyList(), any()))
                .thenReturn(new ComplianceSemanticChecker.SemanticCheckOutcome(List.of(),
                        "台南青仁黑豆茶\n無咖啡因"));

        mockMvc.perform(post("/api/v1/compliance/check")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"","bullets":[],"description":"",
                                 "imageBase64":"iVBORw0KGgo=","imageContentType":"image/png"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.imageText").value("台南青仁黑豆茶\n無咖啡因"));
    }

    @Test
    @DisplayName("全部欄位空白時回 400")
    void rejectsEmptyCopy() throws Exception {
        mockMvc.perform(post("/api/v1/compliance/check")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"","bullets":[],"description":""}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("LLM 未設定或回應錯誤時回 502 並帶訊息")
    void mapsLlmFailureTo502() throws Exception {
        when(semanticChecker.checkWithImageText(any(CopyText.class), anyString(), anyList(), any()))
                .thenThrow(new LlmBadResponseException("尚未設定 LLM_BASE_URL，無法呼叫 AI 服務"));

        mockMvc.perform(post("/api/v1/compliance/check")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"天然酵素飲","bullets":[],"description":"每天一杯。"}
                                """))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.message").value("尚未設定 LLM_BASE_URL，無法呼叫 AI 服務"));
    }
}