package com.example.ABC.copycompliance.compliance;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

/**
 * FR-04 關鍵字／正則規則比對層。
 *
 * 規則來源：準則條文（2024-05-08）與準則 Q&A（108.08.09），
 * 整理於 classpath:compliance/food-compliance-rules.csv。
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

    private final List<Rule> rules;

    public ComplianceRuleChecker() {
        this(loadRules());
    }

    ComplianceRuleChecker(List<Rule> rules) {
        this.rules = List.copyOf(rules);
    }

    public List<String> semanticRules() {
        return rules.stream()
                .filter(r -> "SEMANTIC".equals(r.matchType()))
                .map(r -> r.pattern() + "（" + r.legalBasis() + "，列 " + r.riskLevel() + "）")
                .toList();
    }

    public List<ComplianceFinding> check(CopyText copy) {
        List<ComplianceFinding> findings = new ArrayList<>();
        List<Span> allowSpans = new ArrayList<>();
        checkField(ComplianceField.TITLE, null, copy.title(), findings, allowSpans);
        List<String> bullets = copy.bullets() == null ? List.of() : copy.bullets();
        for (int i = 0; i < bullets.size(); i++) {
            checkField(ComplianceField.BULLET, i, bullets.get(i), findings, allowSpans);
        }
        checkField(ComplianceField.DESCRIPTION, null, copy.description(), findings, allowSpans);
        findings.removeIf(f -> allowSpans.stream().anyMatch(s -> s.covers(f)));
        return deduplicate(findings);
    }

    private void checkField(ComplianceField field, Integer bulletIndex, String text,
                            List<ComplianceFinding> findings, List<Span> allowSpans) {
        if (text == null || text.isBlank()) return;
        for (Rule rule : rules) {
            if ("SEMANTIC".equals(rule.matchType())) continue;
            if ("REGEX".equals(rule.matchType())) {
                Matcher m = Pattern.compile(rule.pattern()).matcher(text);
                while (m.find()) add(field, bulletIndex, text, m.start(), m.end(), rule, findings, allowSpans);
            } else {
                int from = 0;
                while (true) {
                    int start = text.indexOf(rule.pattern(), from);
                    if (start < 0) break;
                    add(field, bulletIndex, text, start, start + rule.pattern().length(), rule, findings, allowSpans);
                    from = start + Math.max(1, rule.pattern().length());
                }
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

    private static List<Rule> loadRules() {
        ClassPathResource resource = new ClassPathResource("compliance/food-compliance-rules.csv");
        try (InputStream in = resource.getInputStream();
             BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            List<Rule> loaded = new ArrayList<>();
            String line;
            boolean header = true;
            while ((line = reader.readLine()) != null) {
                if (header) { header = false; continue; }
                if (line.isBlank()) continue;
                List<String> c = parseCsvLine(line);
                if (c.size() < 9 || !"true".equalsIgnoreCase(c.get(8))) continue;
                loaded.add(new Rule(c.get(0), c.get(2), c.get(3), c.get(4), c.get(5), c.get(6), c.get(7)));
            }
            return loaded;
        } catch (IOException ex) {
            throw new IllegalStateException("無法載入法規規則 compliance/food-compliance-rules.csv", ex);
        }
    }

    private static List<String> parseCsvLine(String line) {
        List<String> cells = new ArrayList<>();
        StringBuilder cell = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);
            if (quoted) {
                if (ch == '"' && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    cell.append('"'); i++;
                } else if (ch == '"') {
                    quoted = false;
                } else {
                    cell.append(ch);
                }
            } else if (ch == '"') {
                quoted = true;
            } else if (ch == ',') {
                cells.add(cell.toString()); cell.setLength(0);
            } else {
                cell.append(ch);
            }
        }
        cells.add(cell.toString());
        return cells;
    }
}
