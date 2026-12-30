package com.example.ABC.copycompliance.compliance;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;

@Service
public class ComplianceCheckService {
	private final ComplianceContextService contextService;
    private final ComplianceRuleChecker ruleChecker;
    private final ComplianceSemanticChecker semanticChecker;

    public ComplianceCheckService(
            ComplianceContextService contextService,
            ComplianceRuleChecker ruleChecker,
            ComplianceSemanticChecker semanticChecker) {

        this.contextService = contextService;
        this.ruleChecker = ruleChecker;
        this.semanticChecker = semanticChecker;
    }

    public List<ComplianceFinding> check(
            Long categoryId,
            CopyText copy) {

        var context = contextService
                .buildCheckContext(categoryId, copy);

        // 第一層　規則檢核
        var ruleFindings = ruleChecker
                .check(copy, categoryId);

        // 第二層　語意檢核
        var semanticRules = new ArrayList<>(
                ruleChecker.semanticRules(categoryId));

        semanticRules.add(
                "絕對化或保證效果的詞句列 MEDIUM");
        semanticRules.add(
                "語意模糊、可能誤導但不明確違規者列 HINT");

        var semanticFindings = semanticChecker.check(
                copy,
                context.legalContext(),
                semanticRules);

        // 合併結果並去重
        var findings = new ArrayList<>(ruleFindings);
        findings.addAll(semanticFindings);

        return ComplianceRuleChecker.deduplicate(findings);
    }
}
