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

import com.example.ABC.copycompliance.compliance.ComplianceRuleRepository;
import com.example.ABC.entity.Category;
import com.example.ABC.entity.CategoryRepository;
import com.example.ABC.entity.ComplianceRule;
import com.example.ABC.copycompliance.law.LawArticleEntity;
import com.example.ABC.copycompliance.law.LawArticleRepository;
import com.example.ABC.copycompliance.law.CategoryLaw;
import com.example.ABC.copycompliance.law.CategoryLawRepository;
import com.example.ABC.copycompliance.law.LawEntity;
import com.example.ABC.copycompliance.law.LawRepository;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import tools.jackson.databind.json.JsonMapper;

/**
 * 後端啟動時自動匯入種子資料，不用手動跑 SQL。
 *
 * - compliance_rules 是空的 → 從 classpath:compliance/food-compliance-rules.csv
 *   匯入 129 條規則。已有資料就跳過，不覆蓋你在資料庫改過的規則。
 * - laws 沒有《食品安全衛生管理法》→ 從 classpath:compliance/food-safety-law.json
 *   匯入 1 部、10 章、70 條。法條已存在就跳過。
 *
 * 資料表由 JPA ddl-auto=update 依 Entity 自動建立。
 * back/db/ 底下的 SQL 是手動匯入的備用方式，兩種選一種即可。
 */
@Component
public class ComplianceDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(ComplianceDataSeeder.class);
    private static final String LAW_NAME = "食品安全衛生管理法";
    private static final String FOOD_LEGAL_SUMMARY = """
            食品廣告需依文案整體表現判斷是否不實、誇張、易生誤解或涉及醫療效能。
            本系統以食品安全衛生管理法及已整理的食品廣告準則／Q&A 作為檢核參考；
            LLM 只能引用本次提供的資料，不得自行編造法條。
            """;

    private final ComplianceRuleRepository ruleRepository;
    private final CategoryRepository categoryRepository;
    private final LawRepository lawRepository;
    private final LawArticleRepository lawArticleRepository;
    private final CategoryLawRepository categoryLawRepository;
    private final JsonMapper jsonMapper;

    public ComplianceDataSeeder(ComplianceRuleRepository ruleRepository,
                                CategoryRepository categoryRepository,
                                LawRepository lawRepository,
                                LawArticleRepository lawArticleRepository,
                                CategoryLawRepository categoryLawRepository,
                                JsonMapper jsonMapper) {
        this.ruleRepository = ruleRepository;
        this.categoryRepository = categoryRepository;
        this.lawRepository = lawRepository;
        this.lawArticleRepository = lawArticleRepository;
        this.categoryLawRepository = categoryLawRepository;
        this.jsonMapper = jsonMapper;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        seedCategories();
        seedRules();
        seedLaw();
        seedCategoryLaw();
    }

    /** 新增可擴充的生活百貨品類；尚無法規的品類會顯示未就緒，不會被送去檢核。 */
    private void seedCategories() {
        seedCategory("FOOD", "食品", FOOD_LEGAL_SUMMARY);
        seedCategory("CLEANING", "清潔用品", null);
        seedCategory("HOUSEHOLD", "生活用品", null);
        seedCategory("COSMETIC", "化妝保養品", null);
        seedCategory("ELECTRICAL", "家電用品", null);
        seedCategory("OTHER", "其他商品", null);
    }

    private void seedCategory(String code, String name, String legalSummary) {
        Category category = categoryRepository.findByCode(code).orElseGet(() -> {
            Category created = new Category();
            created.setCode(code);
            created.setName(name);
            created.setEnabled(true);
            return created;
        });
        if ((category.getLegalSummary() == null || category.getLegalSummary().isBlank())
                && legalSummary != null) {
            category.setLegalSummary(legalSummary);
        }
        categoryRepository.save(category);
    }

    private void seedRules() throws Exception {
        long existing = ruleRepository.count();
        if (existing > 0) {
            log.info("compliance_rules 已有 {} 條規則，跳過自動匯入", existing);
            return;
        }
        Category food = categoryRepository.findByCode("FOOD").orElseGet(() -> {
            Category c = new Category();
            c.setCode("FOOD");
            c.setName("食品");
            c.setEnabled(true);
            return categoryRepository.save(c);
        });
        List<ComplianceRule> rules = new ArrayList<>();
        ClassPathResource resource = new ClassPathResource("compliance/food-compliance-rules.csv");
        try (InputStream in = resource.getInputStream();
             BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            boolean header = true;
            while ((line = reader.readLine()) != null) {
                if (header) {
                    header = false;
                    continue;
                }
                if (line.isBlank()) continue;
                List<String> c = parseCsvLine(line);
                if (c.size() < 9) continue;
                ComplianceRule rule = new ComplianceRule();
                rule.setRuleCode(c.get(0));
                rule.setCategory(food);
                rule.setMatchType(c.get(2));
                rule.setPattern(c.get(3));
                rule.setRiskLevel(c.get(4));
                rule.setLegalBasis(c.get(5));
                rule.setReason(c.get(6));
                rule.setSuggestion(c.get(7));
                rule.setEnabled("true".equalsIgnoreCase(c.get(8)));
                rules.add(rule);
            }
        }
        ruleRepository.saveAll(rules);
        log.info("compliance_rules 自動匯入完成：{} 條規則", rules.size());
    }

    private void seedLaw() throws Exception {
        LawEntity law = lawRepository.findByLawName(LAW_NAME).orElse(null);
        if (law != null && lawArticleRepository.countByLawId(law.getId()) > 0) {
            log.info("《{}》已在資料庫，跳過自動匯入", LAW_NAME);
            return;
        }
        ClassPathResource resource = new ClassPathResource("compliance/food-safety-law.json");
        SeedFile seed;
        try (InputStream in = resource.getInputStream()) {
            seed = jsonMapper.readValue(in.readAllBytes(), SeedFile.class);
        }
        SeedLaw seedLaw = seed.Laws().stream()
                .filter(l -> LAW_NAME.equals(l.LawName()))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("food-safety-law.json 裡找不到《" + LAW_NAME + "》"));
        if (law == null) {
            law = lawRepository.save(new LawEntity(
                    seedLaw.LawLevel(), seedLaw.LawName(), seedLaw.LawURL(),
                    seedLaw.LawCategory(), seedLaw.LawModifiedDate(), seedLaw.EngLawName()));
        }
        List<LawArticleEntity> articles = new ArrayList<>();
        String chapter = "";
        int sortOrder = 0;
        for (SeedArticle a : seedLaw.LawArticles()) {
            sortOrder++;
            String content = a.ArticleContent() == null ? "" : a.ArticleContent().strip();
            if ("C".equals(a.ArticleType())) {
                chapter = content;
            }
            articles.add(new LawArticleEntity(
                    law.getId(), sortOrder, a.ArticleType(), chapter,
                    a.ArticleNo() == null ? "" : a.ArticleNo().strip(), content));
        }
        lawArticleRepository.saveAll(articles);
        log.info("《{}》自動匯入完成：{} 筆（章 + 條）", LAW_NAME, articles.size());
    }

    private void seedCategoryLaw() {
        Category food = categoryRepository.findByCode("FOOD").orElseThrow();
        LawEntity law = lawRepository.findByLawName(LAW_NAME).orElseThrow();
        if (!categoryLawRepository.existsByCategory_IdAndLaw_Id(food.getId(), law.getId())) {
            categoryLawRepository.save(new CategoryLaw(food, law));
            log.info("已將《{}》關聯至食品品類", LAW_NAME);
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
    private record SeedLaw(String LawLevel, String LawName, String LawURL, String LawCategory,
                           String LawModifiedDate, String EngLawName,
                           List<SeedArticle> LawArticles) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record SeedArticle(String ArticleType, String ArticleNo, String ArticleContent) {
    }
}
