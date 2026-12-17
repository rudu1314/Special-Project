
package com.example.ABC.copycompliance;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import com.example.ABC.entity.Category;
import com.example.ABC.entity.ComplianceRule;
import com.example.ABC.repository.CategoryRepository;
import com.example.ABC.repository.ComplianceRuleRepository;
import com.example.ABC.copycompliance.law.LawArticleEntity;
import com.example.ABC.copycompliance.law.LawArticleRepository;
import com.example.ABC.copycompliance.law.LawEntity;
import com.example.ABC.copycompliance.law.LawRepository;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import tools.jackson.databind.json.JsonMapper;

@Component
public class ComplianceDataSeeder implements ApplicationRunner {

    private static final Logger log =
            LoggerFactory.getLogger(ComplianceDataSeeder.class);

    private static final String LAW_NAME = "食品安全衛生管理法";

    private final ComplianceRuleRepository ruleRepository;
    private final CategoryRepository categoryRepository;
    private final LawRepository lawRepository;
    private final LawArticleRepository lawArticleRepository;
    private final JsonMapper jsonMapper;

    public ComplianceDataSeeder(
            ComplianceRuleRepository ruleRepository,
            CategoryRepository categoryRepository,
            LawRepository lawRepository,
            LawArticleRepository lawArticleRepository,
            JsonMapper jsonMapper) {

        this.ruleRepository = ruleRepository;
        this.categoryRepository = categoryRepository;
        this.lawRepository = lawRepository;
        this.lawArticleRepository = lawArticleRepository;
        this.jsonMapper = jsonMapper;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        seedRules();
        seedLaw();
    }

    // 匯入食品合規檢核規則
    private void seedRules() throws Exception {

        long existing = ruleRepository.count();

        if (existing > 0) {
            log.info("compliance_rules 已有 {} 條規則，跳過自動匯入", existing);
            return;
        }

        List<ComplianceRule> rules = new ArrayList<>();

        ClassPathResource resource =
                new ClassPathResource("compliance/food-compliance-rules.csv");

        try (InputStream in = resource.getInputStream();
             BufferedReader reader = new BufferedReader(
                     new InputStreamReader(in, StandardCharsets.UTF_8))) {

            String line;
            boolean header = true;

            while ((line = reader.readLine()) != null) {

                if (header) {
                    header = false;
                    continue;
                }

                if (line.isBlank()) {
                    continue;
                }

                List<String> c = parseCsvLine(line);

                if (c.size() < 9) {
                    continue;
                }

                // CSV category 欄位，例如 FOOD
                String categoryCode = c.get(1).trim();

                // 找到資料庫中對應的 Category
                Category category = categoryRepository
                        .findByCode(categoryCode)
                        .orElseThrow(() -> new IllegalStateException(
                                "找不到分類代碼：" + categoryCode
                        ));

                // 使用專案原本的 ComplianceRule Entity
                ComplianceRule rule = new ComplianceRule();

                rule.setRuleCode(c.get(0).trim());
                rule.setCategory(category);
                rule.setMatchType(c.get(2).trim());
                rule.setPattern(c.get(3));
                rule.setRiskLevel(c.get(4).trim());
                rule.setLegalBasis(c.get(5));
                rule.setReason(c.get(6));
                rule.setSuggestion(c.get(7));
                rule.setEnabled("true".equalsIgnoreCase(c.get(8).trim()));

                rules.add(rule);
            }
        }

        ruleRepository.saveAll(rules);

        log.info("compliance_rules 自動匯入完成：{} 條規則", rules.size());
    }

    // 匯入食品安全衛生管理法
    private void seedLaw() throws Exception {

        LawEntity law = lawRepository
                .findByLawName(LAW_NAME)
                .orElse(null);

        if (law != null &&
                lawArticleRepository.countByLawId(law.getId()) > 0) {

            log.info("《{}》已在資料庫，跳過自動匯入", LAW_NAME);
            return;
        }

        ClassPathResource resource =
                new ClassPathResource("compliance/food-safety-law.json");

        SeedFile seed;

        try (InputStream in = resource.getInputStream()) {
            seed = jsonMapper.readValue(in.readAllBytes(), SeedFile.class);
        }

        SeedLaw seedLaw = seed.Laws().stream()
                .filter(l -> LAW_NAME.equals(l.LawName()))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "food-safety-law.json 裡找不到《" + LAW_NAME + "》"
                ));

        if (law == null) {
            law = lawRepository.save(new LawEntity(
                    seedLaw.LawLevel(),
                    seedLaw.LawName(),
                    seedLaw.LawURL(),
                    seedLaw.LawCategory(),
                    seedLaw.LawModifiedDate(),
                    seedLaw.EngLawName()
            ));
        }

        List<LawArticleEntity> articles = new ArrayList<>();

        String chapter = "";
        int sortOrder = 0;

        for (SeedArticle a : seedLaw.LawArticles()) {

            sortOrder++;

            String content = a.ArticleContent() == null
                    ? ""
                    : a.ArticleContent().strip();

            if ("C".equals(a.ArticleType())) {
                chapter = content;
            }

            articles.add(new LawArticleEntity(
                    law.getId(),
                    sortOrder,
                    a.ArticleType(),
                    chapter,
                    a.ArticleNo() == null
                            ? ""
                            : a.ArticleNo().strip(),
                    content
            ));
        }

        lawArticleRepository.saveAll(articles);

        log.info("《{}》自動匯入完成：{} 筆（章 + 條）",
                LAW_NAME, articles.size());
    }

    // CSV 解析
    private static List<String> parseCsvLine(String line) {

        List<String> cells = new ArrayList<>();
        StringBuilder cell = new StringBuilder();

        boolean quoted = false;

        for (int i = 0; i < line.length(); i++) {

            char ch = line.charAt(i);

            if (quoted) {

                if (ch == '"' &&
                        i + 1 < line.length() &&
                        line.charAt(i + 1) == '"') {

                    cell.append('"');
                    i++;

                } else if (ch == '"') {

                    quoted = false;

                } else {

                    cell.append(ch);
                }

            } else if (ch == '"') {

                quoted = true;

            } else if (ch == ',') {

                cells.add(cell.toString());
                cell.setLength(0);

            } else {

                cell.append(ch);
            }
        }

        cells.add(cell.toString());

        return cells;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record SeedFile(List<SeedLaw> Laws) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record SeedLaw(
            String LawLevel,
            String LawName,
            String LawURL,
            String LawCategory,
            String LawModifiedDate,
            String EngLawName,
            List<SeedArticle> LawArticles) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record SeedArticle(
            String ArticleType,
            String ArticleNo,
            String ArticleContent) {
    }
}
