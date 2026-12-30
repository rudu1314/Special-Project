package com.example.ABC.copycompliance.compliance;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Supplier;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.example.ABC.repository.ComplianceRuleRepository;
/**
 * FR-04 關鍵字／正則規則比對層。
 *
 * 規則來源：MySQL 資料表 compliance_rules（129 條，由
 * back/db/fr04-compliance-rules-mysql.sql 匯入，內容來自
 * 準則條文 2024-05-08 與準則 Q&A 108.08.09）。
 * 每次檢核即時查詢資料庫，所以在資料庫改規則、停用規則，
 * 下一次檢核就生效，不用重新啟動後端。
 * ALLOW 規則只用來抑制被白名單詞句完整涵蓋的風險命中，不產生 finding。
 */
@Service
public class ComplianceRuleChecker {

    public record Rule(String code, String matchType, String pattern, String riskLevel,
                       String legalBasis, String reason, String suggestion) {
    }

    private record Span(ComplianceField field, Integer bulletIndex, int start, int end) {
        boolean covers(ComplianceFinding f) {
            return field == f.field()
                    && java.util.Objects.equals(bulletIndex, f.bulletIndex())
                    && start <= f.start() && end >= f.end();
        }
    }

    private final Function<Long, List<Rule>> ruleSource;

    @Autowired
    public ComplianceRuleChecker(ComplianceRuleRepository repository) {
        this.ruleSource = categoryId -> (categoryId == null
                ? repository.findByEnabledTrueOrderByIdAsc()
                : repository.findByCategory_IdAndEnabledTrueOrderByIdAsc(categoryId)).stream()
                        .map(e -> new Rule(e.getRuleCode(), e.getMatchType(), e.getPattern(),
                                e.getRiskLevel(), e.getLegalBasis(), e.getReason(),
                                e.getSuggestion() == null ? "" : e.getSuggestion()))
                        .toList();
    }

    /** 單元測試用：直接給規則清單，不連資料庫。 */
    ComplianceRuleChecker(List<Rule> rules) {
        List<Rule> copy = List.copyOf(rules);
        this.ruleSource = ignored -> copy;
    }

    private List<Rule> loadRules() {
        return loadRules(null);
    }

    private List<Rule> loadRules(Long categoryId) {
        List<Rule> rules = ruleSource.apply(categoryId);
        if (rules.isEmpty()) {
            // 規則沒匯入就不能檢核，寧可明確報錯，也不要全部放行假裝沒問題。
            throw new IllegalStateException(
                    "compliance_rules 沒有啟用中的規則，請先執行 back/db/fr04-compliance-rules-mysql.sql 匯入 129 條規則");
        }
        return rules;
    }

    public List<String> semanticRules() {
        return semanticRules(null);
    }

    /** 只帶入所選品類的語意規則，並限制數量以控制 LLM 輸入長度。 */
    public List<String> semanticRules(Long categoryId) {
        return loadRules(categoryId).stream()
                .filter(r -> "SEMANTIC".equals(r.matchType()))
                .map(r -> r.pattern() + "（" + r.legalBasis() + "，列 " + r.riskLevel() + "）")
                .limit(15)
                .toList();
    }

    public List<ComplianceFinding> check(CopyText copy) {
        return check(copy, null);
    }

    public List<ComplianceFinding> check(CopyText copy, Long categoryId) {
        List<Rule> rules = loadRules(categoryId);
        List<ComplianceFinding> findings = new ArrayList<>();
        List<Span> allowSpans = new ArrayList<>();
        checkField(rules, ComplianceField.TITLE, null, copy.title(), findings, allowSpans);
        List<String> bullets = copy.bullets() == null ? List.of() : copy.bullets();
        for (int i = 0; i < bullets.size(); i++) {
            checkField(rules, ComplianceField.BULLET, i, bullets.get(i), findings, allowSpans);
        }
        checkField(rules, ComplianceField.DESCRIPTION, null, copy.description(), findings, allowSpans);
        findings.removeIf(f -> allowSpans.stream().anyMatch(s -> s.covers(f)));
        return deduplicate(findings);
    }

    private void checkField(List<Rule> rules, ComplianceField field, Integer bulletIndex, String text,
                            List<ComplianceFinding> findings, List<Span> allowSpans) {
        if (text == null || text.isBlank()) return;
        
        for (Rule rule : rules) {
//        	switch(rule.matchType()) {
//        		case "KEYWORD"->{ // 關鍵字比對
//        			int from = 0;
//        			while(true) {
//        				int start = text.indexOf(rule.pattern(), from);
//        				if(start < 0) break;
//        				add(field, bulletIndex, text, start ,start + rule.pattern().length(), rule, findings, allowSpans);
//        				from = start + Math.max(1, rule.pattern().length());
//        			}
//        		}
//        		case "SEMETIC" ->{ // 語意判斷（LLM，待實作）
//	        		continue;
//	        	}
//	        	case "REGEX" ->{ // 正規表示比對邏輯
//	        		Matcher m = Pattern.compile(rule.pattern()).matcher(text);
//	        		while (m.find()) add(field, bulletIndex, text, m.start(), m.end(), rule, findings, allowSpans);
//	        	}
//	        	default ->{ // 未知類型處理
//	        		throw new IllegalStateException(
//	        				"規則" + rule.code() + "的 matchType 不合法：" + rule.matchType);
//	        	}
//	        }
            if ("SEMANTIC".equals(rule.matchType())) continue;
            else if ("REGEX".equals(rule.matchType())) {
                Matcher m = Pattern.compile(rule.pattern()).matcher(text);
                while (m.find()) add(field, bulletIndex, text, m.start(), m.end(), rule, findings, allowSpans);
            } else if("KEYWORD".equals(rule.matchType())) {
                int from = 0;
                while (true) {
                    int start = text.indexOf(rule.pattern(), from);
                    if (start < 0) break;
                    add(field, bulletIndex, text, start, start + rule.pattern().length(), rule, findings, allowSpans);
                    from = start + Math.max(1, rule.pattern().length());
                }
            } else {
            	throw new IllegalStateException(
        				"規則" + rule.code() + "的 matchType 不合法：" + rule.matchType);
            }
        }
    }

    private void add(ComplianceField field, Integer bulletIndex, String text, int start, int end,
                     Rule rule, List<ComplianceFinding> findings, List<Span> allowSpans) {
        if ("ALLOW".equals(rule.riskLevel())) {
            allowSpans.add(new Span(field, bulletIndex, start, end));
            return;
        }
        findings.add(new ComplianceFinding(field, bulletIndex, text.substring(start, end), start, end,
                RiskLevel.valueOf(rule.riskLevel()), rule.legalBasis(), rule.reason(), rule.suggestion()));
    }

    /** 重疊命中保留範圍較長者；同範圍保留風險較高者。 */
    static List<ComplianceFinding> deduplicate(List<ComplianceFinding> input) {
        List<ComplianceFinding> sorted = new ArrayList<>(input);
        sorted.sort(Comparator
                .comparingInt((ComplianceFinding f) -> f.end() - f.start()).reversed()
                .thenComparingInt(f -> f.riskLevel().ordinal()));
        List<ComplianceFinding> kept = new ArrayList<>();
        for (ComplianceFinding f : sorted) {
            boolean overlaps = kept.stream().anyMatch(k -> k.field() == f.field()
                    && java.util.Objects.equals(k.bulletIndex(), f.bulletIndex())
                    && k.start() < f.end() && f.start() < k.end());
            if (!overlaps) kept.add(f);
        }
        kept.sort(Comparator.comparingInt((ComplianceFinding f) -> f.field().ordinal())
                .thenComparingInt(f -> f.bulletIndex() == null ? -1 : f.bulletIndex())
                .thenComparingInt(ComplianceFinding::start));
        return kept;
    }
}
