package com.example.ABC.copycompliance;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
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
        seedAdditionalLaws();
        seedLawAttachments();
        seedCategoryRules();
        seedDetailedRules();
    }

    private void seedCategories() {
        seedCategory("FOOD", "食品", FOOD_LEGAL_SUMMARY);
        seedCategory("CLEANING", "清潔用品", "依商品用途判斷適用法規。一般清潔劑依商品標示法；食品用洗潔劑及環境用藥須另核對其專法與許可內容。公平交易法第21條及消費者保護法第22條適用於廣告真實性。");
        seedCategory("HOUSEHOLD", "生活用品", "依商品標示法及適用之品目標示基準檢查標示。廣告應符合公平交易法第21條及消費者保護法第22條。");
        seedCategory("COSMETIC", "化妝保養品", "依化粧品衛生安全管理法第7、10條及化粧品標示宣傳廣告涉及虛偽誇大或醫療效能認定準則，綜合判斷宣稱並核對附件所列詞句。另適用公平交易法及消費者保護法。");
        seedCategory("ELECTRICAL", "家電用品", "依商品標示法、電器及電子商品標示基準與商品檢驗法，核對型號、規格、額定資訊、警語及應施檢驗商品的證明。廣告宣稱須有依據。");
        seedCategory("OTHER", "其他商品", "依商品標示法及實際商品類型確認特別法。廣告應符合公平交易法第21條及消費者保護法第22條。");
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

    /** 補入各品類法規，保留資料庫中已存在的法規及關聯設定。 */
    private void seedAdditionalLaws() throws Exception {
        Map<String, List<String>> categoriesByLaw = Map.ofEntries(
                Map.entry("食品安全衛生管理法", List.of("FOOD", "CLEANING")),
                Map.entry("食品及相關產品標示宣傳廣告涉及不實誇張易生誤解或醫療效能認定準則", List.of("FOOD")),
                Map.entry("化粧品衛生安全管理法", List.of("COSMETIC")),
                Map.entry("化粧品標示宣傳廣告涉及虛偽誇大或醫療效能認定準則", List.of("COSMETIC")),
                Map.entry("商品標示法", List.of("CLEANING", "HOUSEHOLD", "ELECTRICAL", "OTHER")),
                Map.entry("食品用洗潔劑衛生標準（96.09.20訂定）", List.of("CLEANING")),
                Map.entry("環境用藥管理法", List.of("CLEANING")),
                Map.entry("電器及電子商品標示基準", List.of("ELECTRICAL")),
                Map.entry("商品檢驗法", List.of("ELECTRICAL")),
                Map.entry("公平交易法", List.of("FOOD", "COSMETIC", "CLEANING", "HOUSEHOLD", "ELECTRICAL", "OTHER")),
                Map.entry("消費者保護法", List.of("FOOD", "COSMETIC", "CLEANING", "HOUSEHOLD", "ELECTRICAL", "OTHER")));
        ClassPathResource resource = new ClassPathResource("compliance/category-laws.json");
        SeedFile seed;
        try (InputStream in = resource.getInputStream()) {
            seed = jsonMapper.readValue(in.readAllBytes(), SeedFile.class);
        }
        for (SeedLaw source : seed.Laws()) {
            List<String> codes = categoriesByLaw.get(source.LawName());
            if (codes == null) throw new IllegalStateException("法規尚未設定品類：" + source.LawName());
            LawEntity law = lawRepository.findByLawName(source.LawName()).orElseGet(() ->
                    lawRepository.save(new LawEntity(source.LawLevel(), source.LawName(), source.LawURL(),
                            source.LawCategory(), source.LawModifiedDate(), source.EngLawName())));
            if (lawArticleRepository.countByLawId(law.getId()) == 0) {
                List<LawArticleEntity> articles = new ArrayList<>();
                String chapter = "";
                int order = 0;
                for (SeedArticle article : source.LawArticles()) {
                    String content = article.ArticleContent() == null ? "" : article.ArticleContent().strip();
                    if ("C".equals(article.ArticleType())) chapter = content;
                    articles.add(new LawArticleEntity(law.getId(), ++order, article.ArticleType(), chapter,
                            article.ArticleNo() == null ? "" : article.ArticleNo().strip(), content));
                }
                lawArticleRepository.saveAll(articles);
            } else {
                for (LawArticleEntity article : lawArticleRepository.findByLawIdOrderBySortOrderAsc(law.getId())) {
                    int index = article.getSortOrder() - 1;
                    if (index < 0 || index >= source.LawArticles().size()) continue;
                    SeedArticle expected = source.LawArticles().get(index);
                    // 修正早期匯入時 XML 節點被轉成型別名稱的資料。
                    if ("System.Xml.XmlElement".equals(article.getArticleContent())) {
                        article.setArticleContent(expected.ArticleContent());
                        article.setArticleNo(expected.ArticleNo());
                        lawArticleRepository.save(article);
                        continue;
                    }
                    if (!source.LawName().equals("食品用洗潔劑衛生標準（96.09.20訂定）")) continue;
                    String correct = expected.ArticleNo();
                    if (correct != null && correct.endsWith(" 條")
                            && correct.replace(" 條", " 點").equals(article.getArticleNo())
                            && expected.ArticleContent().strip().equals(article.getArticleContent())) {
                        article.setArticleNo(correct);
                        lawArticleRepository.save(article);
                    }
                }
            }
            for (String code : codes) {
                Category category = categoryRepository.findByCode(code).orElseThrow();
                if (!categoryLawRepository.existsByCategory_IdAndLaw_Id(category.getId(), law.getId())) {
                    categoryLawRepository.save(new CategoryLaw(category, law));
                }
            }
        }
        log.info("品類法規匯入完成，共 {} 部", seed.Laws().size());
    }

    private record LawAttachment(String lawName, String fileId, String title, int pages) { }

    /** 官方附件依頁存入條文表，供檢核時檢索。 */
    private void seedLawAttachments() throws Exception {
        String cosmetic = "化粧品標示宣傳廣告涉及虛偽誇大或醫療效能認定準則";
        String food = "食品及相關產品標示宣傳廣告涉及不實誇張易生誤解或醫療效能認定準則";
        List<LawAttachment> attachments = List.of(
                new LawAttachment(cosmetic, "0000249590", "附件一", 1),
                new LawAttachment(cosmetic, "0000249591", "附件二", 6),
                new LawAttachment(cosmetic, "0000249592", "附件三", 1),
                new LawAttachment(cosmetic, "0000249593", "附件四", 1),
                new LawAttachment(food, "0000250007", "附件一", 1),
                new LawAttachment(food, "0000368191", "附件二", 3),
                new LawAttachment("食品用洗潔劑衛生標準（96.09.20訂定）", "0000160715", "附表一", 5),
                new LawAttachment("食品用洗潔劑衛生標準（96.09.20訂定）", "0000375016", "附表二", 1));
        for (LawAttachment attachment : attachments) {
            LawEntity law = lawRepository.findByLawName(attachment.lawName()).orElseThrow();
            List<LawArticleEntity> existing = lawArticleRepository.findByLawIdOrderBySortOrderAsc(law.getId());
            boolean complete = java.util.stream.IntStream.rangeClosed(1, attachment.pages()).allMatch(page ->
                    existing.stream().anyMatch(a -> (attachment.title() + " 第 " + page + " 頁").equals(a.getArticleNo())));
            if (complete) continue;
            int order = existing.stream().mapToInt(LawArticleEntity::getSortOrder).max().orElse(0);
            ClassPathResource pdf = new ClassPathResource("compliance/attachments/" + attachment.fileId() + ".pdf");
            try (InputStream in = pdf.getInputStream(); PDDocument document = Loader.loadPDF(in.readAllBytes())) {
                PDFTextStripper stripper = new PDFTextStripper();
                stripper.setSortByPosition(true);
                for (int page = 1; page <= document.getNumberOfPages(); page++) {
                    String number = attachment.title() + " 第 " + page + " 頁";
                    boolean present = existing.stream().anyMatch(a -> number.equals(a.getArticleNo()));
                    if (present) continue;
                    stripper.setStartPage(page);
                    stripper.setEndPage(page);
                    String content = stripper.getText(document).strip();
                    if (content.isBlank()) {
                        log.warn("附件 {} {} 無可擷取文字，請參閱原始 PDF", attachment.fileId(), number);
                        continue;
                    }
                    String source = "來源：https://law.moj.gov.tw/LawClass/LawGetFile.ashx?FileId="
                            + attachment.fileId() + "&lan=C\n";
                    lawArticleRepository.save(new LawArticleEntity(law.getId(), ++order, "A", "法規附件", number,
                            source + content));
                }
            }
        }
    }

    /** 新增語意檢核規則，既有規則由管理端維護。 */
    private void seedCategoryRules() {
        for (String code : List.of("FOOD", "COSMETIC", "CLEANING", "HOUSEHOLD", "ELECTRICAL", "OTHER")) {
            seedSemanticRule(code, "COMMON-AD", "依公平交易法第21條，檢查價格、品質、用途、產地、認證等是否有虛偽不實或引人錯誤之宣稱。需要事證才能判定時提示人工確認。",
                    "公平交易法第21條", "廣告資訊可能引人錯誤");
            seedSemanticRule(code, "COMMON-CONSUMER", "依消費者保護法第22條，檢查廣告內容是否可能不實或無法履行；無法從文案確認時提示核對事證。",
                    "消費者保護法第22條", "廣告內容需與事實相符");
        }
        seedSemanticRule("COSMETIC", "AD", "依化粧品衛生安全管理法第10條及認定準則第2至5條，判斷是否虛偽誇大、超出化粧品範圍或涉及醫療效能。依整體語意及產品種類判斷，通常可用詞句須符合附件條件。",
                "化粧品衛生安全管理法第10條、化粧品標示宣傳廣告涉及虛偽誇大或醫療效能認定準則第2至5條", "化粧品宣稱可能涉及虛偽誇大或醫療效能");
        seedSemanticRule("COSMETIC", "LABEL", "依化粧品衛生安全管理法第7條核對文案中已提供的品名、用途、用法與成分資訊，資訊不足時提示人工確認。",
                "化粧品衛生安全管理法第7條", "化粧品標示資訊需核對");
        seedSemanticRule("CLEANING", "USE", "先判斷清潔用品用途。食品用洗潔劑須核對食品用洗潔劑衛生標準；屬環境用藥者須核對許可及登記內容，不得逾越登記內容宣稱。一般清潔劑不得直接套用環境用藥規則。",
                "食品用洗潔劑衛生標準、環境用藥管理法", "清潔用品用途或功效需核對");
        for (String code : List.of("CLEANING", "HOUSEHOLD", "OTHER")) {
            ruleRepository.findByRuleCode("SEED-" + code + "-LABEL").ifPresent(rule -> {
                if ("商品標示法第9、10條".equals(rule.getLegalBasis())
                        && rule.getPattern() != null
                        && rule.getPattern().startsWith("依商品標示法第9、10條及適用品目基準")) {
                    rule.setPattern(rule.getPattern().replace("第9、10條", "第6、7、9、10條"));
                    rule.setLegalBasis("商品標示法第6、7、9、10條");
                    ruleRepository.save(rule);
                }
            });
            seedSemanticRule(code, "LABEL", "依商品標示法第6、7、9、10條及適用品目基準，檢查文案中商品名稱、主要材料、用途、使用方法與注意事項是否一致；是否須標示依商品性質判斷。",
                    "商品標示法第6、7、9、10條", "商品標示資訊需核對");
        }
        seedSemanticRule("ELECTRICAL", "LABEL", "依電器及電子商品標示基準第3、4點，依硬體、軟體或零組件核對型號、額定資訊、規格及警語；宣稱檢驗合格時須確認是否為應施檢驗商品及證明。",
                "電器及電子商品標示基準第3、4點、商品檢驗法", "電器規格或檢驗宣稱需核對");
    }

    private void seedSemanticRule(String categoryCode, String suffix, String pattern, String basis, String reason) {
        String ruleCode = "SEED-" + categoryCode + "-" + suffix;
        if (ruleRepository.existsByRuleCode(ruleCode)) return;
        Category category = categoryRepository.findByCode(categoryCode).orElseThrow();
        ComplianceRule rule = new ComplianceRule();
        rule.setRuleCode(ruleCode);
        rule.setCategory(category);
        rule.setMatchType("SEMANTIC");
        rule.setPattern(pattern);
        rule.setRiskLevel("MEDIUM");
        rule.setLegalBasis(basis);
        rule.setReason(reason);
        rule.setSuggestion("核對適用法規、產品資料及佐證後調整宣稱。");
        rule.setEnabled(true);
        ruleRepository.save(rule);
    }

    private record DetailedRule(String code, List<String> categories, String basis, String instruction) { }
    private record DetailedRules(List<DetailedRule> rules) { }
    private record ClauseSelection(String key, String lawName, List<String> categories, List<String> articles) { }

    /** 將標示與廣告條文依款拆分，連同附件頁面建立各品類的語意規則。 */
    private void seedDetailedRules() throws Exception {
        DetailedRules curated;
        SeedFile laws;
        try (InputStream in = new ClassPathResource("compliance/detailed-rules.json").getInputStream()) {
            curated = jsonMapper.readValue(in.readAllBytes(), DetailedRules.class);
        }
        try (InputStream in = new ClassPathResource("compliance/category-laws.json").getInputStream()) {
            laws = jsonMapper.readValue(in.readAllBytes(), SeedFile.class);
        }
        Map<String, Category> categories = new java.util.HashMap<>();
        for (String code : List.of("FOOD", "COSMETIC", "CLEANING", "HOUSEHOLD", "ELECTRICAL", "OTHER")) {
            categories.put(code, categoryRepository.findByCode(code).orElseThrow());
        }
        java.util.Set<String> existing = new java.util.HashSet<>();
        ruleRepository.findAll().forEach(rule -> existing.add(rule.getRuleCode()));
        List<ComplianceRule> pending = new ArrayList<>();
        for (DetailedRule rule : curated.rules()) {
            for (String category : rule.categories()) {
                addDetailedRule(pending, existing, categories.get(category), rule.code() + "-" + category,
                        rule.basis(), rule.instruction());
            }
        }
        List<ClauseSelection> selections = List.of(
                new ClauseSelection("F22", "食品安全衛生管理法", List.of("FOOD"), List.of("第 22 條", "第 24 條", "第 25 條", "第 26 條")),
                new ClauseSelection("F27", "食品安全衛生管理法", List.of("CLEANING"), List.of("第 27 條")),
                new ClauseSelection("C7", "化粧品衛生安全管理法", List.of("COSMETIC"), List.of("第 7 條")),
                new ClauseSelection("C10", "化粧品衛生安全管理法", List.of("COSMETIC"), List.of("第 10 條")),
                new ClauseSelection("G", "商品標示法", List.of("CLEANING", "HOUSEHOLD", "ELECTRICAL", "OTHER"),
                        List.of("第 6 條", "第 7 條", "第 9 條", "第 10 條", "第 11 條")),
                new ClauseSelection("E", "電器及電子商品標示基準", List.of("ELECTRICAL"), List.of("第 3 點", "第 4 點")),
                new ClauseSelection("W", "食品用洗潔劑衛生標準（96.09.20訂定）", List.of("CLEANING"),
                        List.of("第 2 條", "第 3 條", "第 4 條", "第 5 條")));
        for (ClauseSelection selection : selections) {
            SeedLaw law = laws.Laws().stream().filter(l -> l.LawName().equals(selection.lawName())).findFirst().orElseThrow();
            for (int a = 0; a < selection.articles().size(); a++) {
                String number = selection.articles().get(a);
                SeedArticle article = law.LawArticles().stream().filter(x -> number.equals(x.ArticleNo())).findFirst().orElseThrow();
                String[] parts = article.ArticleContent().split("(?m)(?=^[\\t ]*[一二三四五六七八九十]+、)");
                String intro = parts.length > 1 ? parts[0].strip() : "";
                boolean startsWithClause = intro.matches("(?s)^[一二三四五六七八九十]+、.*");
                if (startsWithClause) intro = "";
                int first = parts.length > 1 && !startsWithClause && !intro.isEmpty() ? 1 : 0;
                for (int p = first; p < parts.length; p++) {
                    String clause = parts[p].strip();
                    if (clause.isEmpty()) continue;
                    var clauseNumber = java.util.regex.Pattern.compile("^([一二三四五六七八九十]+)、").matcher(clause);
                    String basis = law.LawName() + " " + number + (clauseNumber.find() ? " 第" + clauseNumber.group(1) + "款" : "");
                    String instruction = "依適用範圍檢查下列規定。僅在文案涉及該事項時判斷；標示缺漏須有完整標示資料才能認定，"
                            + "資料不足時提示人工確認。\n" + intro + "\n" + clause;
                    for (String category : selection.categories()) {
                        addDetailedRule(pending, existing, categories.get(category),
                                "CLAUSE-" + selection.key() + "-" + a + "-" + p + "-" + category, basis, instruction);
                    }
                }
            }
        }
        for (String[] item : List.of(new String[]{"FOOD", "食品及相關產品標示宣傳廣告涉及不實誇張易生誤解或醫療效能認定準則"},
                new String[]{"COSMETIC", "化粧品標示宣傳廣告涉及虛偽誇大或醫療效能認定準則"},
                new String[]{"CLEANING", "食品用洗潔劑衛生標準（96.09.20訂定）"})) {
            LawEntity law = lawRepository.findByLawName(item[1]).orElseThrow();
            for (LawArticleEntity article : lawArticleRepository.findByLawIdOrderBySortOrderAsc(law.getId())) {
                if (!"法規附件".equals(article.getChapterTitle())) continue;
                String instruction = "依附件的品目、成分、條件與註記判斷詞句是否適用，避免僅憑詞句認定違規。清潔用品僅於食品用且符合附表用途時核對。\n"
                        + article.getArticleContent();
                addDetailedRule(pending, existing, categories.get(item[0]),
                        "ATT-" + item[0] + "-" + article.getSortOrder(), item[1] + " " + article.getArticleNo(), instruction);
            }
        }
        ruleRepository.saveAll(pending);
        log.info("新增法規細項語意規則 {} 條", pending.size());
    }

    private void addDetailedRule(List<ComplianceRule> pending, java.util.Set<String> existing, Category category,
                                 String code, String basis, String instruction) {
        if (category == null) throw new IllegalArgumentException("未知品類：" + code);
        if (!existing.add(code)) return;
        ComplianceRule rule = new ComplianceRule();
        rule.setRuleCode(code);
        rule.setCategory(category);
        rule.setMatchType("SEMANTIC");
        rule.setPattern(instruction);
        rule.setRiskLevel("MEDIUM");
        rule.setLegalBasis(basis);
        rule.setReason("依適用條件核對法規宣稱與標示");
        rule.setSuggestion("核對產品資料及佐證後調整文案。");
        rule.setEnabled(true);
        pending.add(rule);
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
