package com.example.ABC.copycompliance.compliance;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.example.ABC.copycompliance.common.exception.LlmBadResponseException;
import com.example.ABC.copycompliance.common.exception.LlmRateLimitedException;

/**
 * 測試用檢核 API：直接輸入文案文字，合併規則比對層與 LLM 語意層結果。
 *
 * 規則來源為準則條文（2024-05-08）與準則 Q&A（108.08.09），
 * 整理於 classpath:compliance/food-compliance-rules.csv。
 * 正式版 FR-04 會改成 POST /api/v1/copies/{id}/check，改從 DB 載入文案與規則。
 */
@RestController
@RequestMapping("/api/v1/compliance")
public class ComplianceCheckController {

    // 依準則第 3～5 條整理；正式版改從 categories.legal_summary 載入
    private static final String LEGAL_SUMMARY = """
            準則第3條：標示、宣傳或廣告是否涉及不實、誇張、易生誤解或醫療效能，
            應就品名、文字、圖案、符號、影像、聲音等整體表現綜合判斷。
            準則第4條：與事實不符、無證據或證據不足、涉及維持或改變人體器官組織生理外觀功能、
            引用機關公文書字號者，認定涉及不實、誇張或易生誤解；一般食品以「健康」為品名之一部分者亦同，
            取得許可之健康食品除外。附件一通常可使用詞句不認定違規；附件二營養素生理功能詞句須符合其條件。
            準則第5條：涉及預防、改善、減輕、診斷或治療疾病或症狀、減輕降低導致疾病之體內成分、
            或中藥材效能者，認定涉及醫療效能。
            """;

    private static final List<String> EXTRA_SEMANTIC_RULES = List.of(
            "絕對化或保證效果的詞句（如最、第一、保證、立即），列 MEDIUM",
            "語意模糊、可能誤導但不明確違規者，列 HINT");

    private final ComplianceSemanticChecker semanticChecker;
    private final ComplianceRuleChecker ruleChecker;

    public ComplianceCheckController(ComplianceSemanticChecker semanticChecker,
                                     ComplianceRuleChecker ruleChecker) {
        this.semanticChecker = semanticChecker;
        this.ruleChecker = ruleChecker;
    }

    public record CheckRequest(String title, List<String> bullets, String description) {
    }

    public record Summary(long high, long medium, long hint) {
    }

    public record CheckResponse(
            boolean hasIssues,
            boolean submittable,
            Summary summary,
            List<ComplianceFinding> findings,
            String disclaimer) {
    }

    @PostMapping("/check")
    public CheckResponse check(@RequestBody CheckRequest request) {
        List<String> bullets = request.bullets() == null ? List.of()
                : request.bullets().stream().filter(b -> b != null && !b.isBlank()).toList();
        if (isBlank(request.title()) && bullets.isEmpty() && isBlank(request.description())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "請至少輸入標題、賣點或描述其中一項");
        }

        CopyText copy = new CopyText(request.title(), bullets, request.description());
        List<ComplianceFinding> ruleFindings = ruleChecker.check(copy);
        List<String> semanticRules = new java.util.ArrayList<>(ruleChecker.semanticRules());
        semanticRules.addAll(EXTRA_SEMANTIC_RULES);
        List<ComplianceFinding> semanticFindings = semanticChecker.check(copy, LEGAL_SUMMARY, semanticRules);
        List<ComplianceFinding> merged = new java.util.ArrayList<>(ruleFindings);
        merged.addAll(semanticFindings);
        List<ComplianceFinding> findings = ComplianceRuleChecker.deduplicate(merged);

        Summary summary = new Summary(
                count(findings, RiskLevel.HIGH),
                count(findings, RiskLevel.MEDIUM),
                count(findings, RiskLevel.HINT));

        return new CheckResponse(
                !findings.isEmpty(),
                summary.high() == 0,
                summary,
                findings,
                "檢核結果僅供風險提示，不構成法律意見；未標示風險不代表一定合法，最終仍需人工確認。");
    }

    @ExceptionHandler(LlmRateLimitedException.class)
    public ResponseEntity<Map<String, String>> handleRateLimited(LlmRateLimitedException ex) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(Map.of("message", ex.getMessage()));
    }

    @ExceptionHandler(LlmBadResponseException.class)
    public ResponseEntity<Map<String, String>> handleBadResponse(LlmBadResponseException ex) {
        return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                .body(Map.of("message", ex.getMessage()));
    }

    private static long count(List<ComplianceFinding> findings, RiskLevel level) {
        return findings.stream().filter(f -> f.riskLevel() == level).count();
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
