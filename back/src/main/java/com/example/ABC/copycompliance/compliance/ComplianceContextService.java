package com.example.ABC.copycompliance.compliance;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.example.ABC.copycompliance.law.CategoryLaw;
import com.example.ABC.copycompliance.law.CategoryLawRepository;
import com.example.ABC.copycompliance.law.LawArticleEntity;
import com.example.ABC.copycompliance.law.LawArticleRepository;
import com.example.ABC.copycompliance.law.LawRepository;
import com.example.ABC.copycompliance.law.LawEntity;
import com.example.ABC.entity.Category;
import com.example.ABC.entity.CategoryRepository;
import com.example.ABC.copycompliance.compliance.ComplianceRuleRepository;

/** 依品類挑出少量法規條文和已審核案例，避免把整部法規送進 LLM。 */
@Service
public class ComplianceContextService {
    private static final int MAX_ARTICLES = 4;
    private static final int MAX_CASES = 2;
    private static final Pattern HAN_RUN = Pattern.compile("\\p{IsHan}+");
    private static final Pattern LATIN_WORD = Pattern.compile("[A-Za-z0-9]{3,}");

    public record CategoryOption(Long id, String code, String name, boolean readyToCheck,
                                 long lawCount, long articleCount, long caseCount) { }

    public record CheckContext(Long categoryId, String categoryCode, String categoryName,
                               String legalContext, long articleCount, long caseCount) { }

    private final CategoryRepository categoryRepository;
    private final CategoryLawRepository categoryLawRepository;
    private final LawArticleRepository lawArticleRepository;
    private final LawRepository lawRepository;
    private final ComplianceCaseRepository caseRepository;
    private final ComplianceRuleRepository ruleRepository;

    public ComplianceContextService(CategoryRepository categoryRepository,
                                    CategoryLawRepository categoryLawRepository,
                                    LawArticleRepository lawArticleRepository,
                                    LawRepository lawRepository,
                                    ComplianceCaseRepository caseRepository,
                                    ComplianceRuleRepository ruleRepository) {
        this.categoryRepository = categoryRepository;
        this.categoryLawRepository = categoryLawRepository;
        this.lawArticleRepository = lawArticleRepository;
        this.lawRepository = lawRepository;
        this.caseRepository = caseRepository;
        this.ruleRepository = ruleRepository;
    }

    @Transactional(readOnly = true)
    public List<CategoryOption> listCategories() {
        return categoryRepository.findByEnabledTrueOrderByNameAsc().stream().map(category -> {
            long lawCount = categoryLawRepository.countByCategory_IdAndEnabledTrue(category.getId());
            long articleCount = articlesFor(category.getId()).stream()
                    .filter(article -> "A".equalsIgnoreCase(article.getArticleType())).count();
            long caseCount = caseRepository.countByCategory_IdAndEnabledTrueAndReviewedTrue(category.getId());
            long ruleCount = ruleRepository.countByCategory_IdAndEnabledTrue(category.getId());
            return new CategoryOption(category.getId(), category.getCode(), category.getName(),
                    lawCount > 0 && articleCount > 0 && ruleCount > 0,
                    lawCount, articleCount, caseCount);
        }).toList();
    }

    @Transactional(readOnly = true)
    public Long defaultFoodCategoryId() {
        return categoryRepository.findByCode("FOOD")
                .filter(category -> Boolean.TRUE.equals(category.getEnabled()))
                .map(Category::getId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT,
                        "資料庫尚未建立啟用中的食品類別；本次未呼叫 LLM。"));
    }

    @Transactional(readOnly = true)
    public CheckContext buildCheckContext(Long categoryId, CopyText copy) {
        if (categoryId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "請先選擇商品類別");
        }
        Category category = categoryRepository.findById(categoryId)
                .filter(c -> Boolean.TRUE.equals(c.getEnabled()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "找不到啟用中的商品類別"));
        if (ruleRepository.countByCategory_IdAndEnabledTrue(categoryId) == 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "此商品類別尚未建立檢核規則；本次未呼叫 LLM。請選擇已有法規與規則的類別。");
        }

        List<LawArticleEntity> allArticles = articlesFor(categoryId).stream()
                .filter(a -> "A".equalsIgnoreCase(a.getArticleType())).toList();
        if (allArticles.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "此商品類別尚未關聯法規條文；本次未呼叫 LLM。請先完成該類別的法規資料設定。");
        }

        List<ComplianceRuleChecker.Rule> rules = ruleRepository
                .findByCategory_IdAndEnabledTrueOrderByIdAsc(categoryId).stream()
                .map(r -> new ComplianceRuleChecker.Rule(r.getRuleCode(), r.getMatchType(), r.getPattern(),
                        r.getRiskLevel(), r.getLegalBasis(), r.getReason(), r.getSuggestion()))
                .toList();
        String relevanceText = copyText(copy) + " " + rules.stream()
                .map(r -> nullToEmpty(r.pattern()) + " " + nullToEmpty(r.reason()) + " " + nullToEmpty(r.legalBasis()))
                .reduce("", (a, b) -> a + " " + b);
        Set<String> terms = terms(relevanceText);

        List<LawArticleEntity> selectedArticles = allArticles.stream()
                .sorted(Comparator.<LawArticleEntity>comparingInt(a -> relevanceScore(
                        terms, a.getArticleContent() + " " + nullToEmpty(a.getChapterTitle())))
                        .reversed().thenComparingInt(LawArticleEntity::getSortOrder))
                .limit(MAX_ARTICLES)
                .toList();

        List<ComplianceCase> selectedCases = caseRepository
                .findByCategory_IdAndEnabledTrueAndReviewedTrueOrderByIdAsc(categoryId).stream()
                .sorted(Comparator.<ComplianceCase>comparingInt(c -> relevanceScore(terms,
                        c.getCaseTitle() + " " + c.getScenario() + " " + nullToEmpty(c.getMatchedText())
                                + " " + nullToEmpty(c.getReason())))
                        .reversed().thenComparing(ComplianceCase::getId))
                .limit(MAX_CASES)
                .toList();

        String context = formatContext(category, selectedArticles, selectedCases);
        return new CheckContext(category.getId(), category.getCode(), category.getName(), context,
                selectedArticles.size(), selectedCases.size());
    }

    private List<LawArticleEntity> articlesFor(Long categoryId) {
        List<LawArticleEntity> result = new ArrayList<>();
        for (CategoryLaw link : categoryLawRepository.findByCategory_IdAndEnabledTrueOrderByIdAsc(categoryId)) {
            result.addAll(lawArticleRepository.findByLawIdOrderBySortOrderAsc(link.getLaw().getId()));
        }
        return result;
    }

    private String formatContext(Category category, List<LawArticleEntity> articles,
                                 List<ComplianceCase> cases) {
        StringBuilder text = new StringBuilder("品類：").append(category.getName()).append('\n');
        if (category.getLegalSummary() != null && !category.getLegalSummary().isBlank()) {
            text.append("品類法規摘要（資料庫）：\n")
                    .append(limit(category.getLegalSummary(), 1800)).append("\n\n");
        }
        text.append("本次從資料庫取出的相關法規條文：\n");
        for (LawArticleEntity article : articles) {
            String lawName = lawRepository.findById(article.getLawId()).map(LawEntity::getLawName).orElse("未命名法規");
            text.append("- 《").append(lawName).append("》 ")
                    .append(nullToEmpty(article.getChapterTitle())).append(' ')
                    .append(nullToEmpty(article.getArticleNo())).append("：")
                    .append(limit(article.getArticleContent(), 1200)).append('\n');
        }
        if (cases.isEmpty()) {
            text.append("\n已審核案例：目前此品類沒有已審核案例；不得自行假設案例。\n");
        } else {
            text.append("\n已審核案例（僅供判斷參考）：\n");
            for (ComplianceCase c : cases) {
                text.append("- 案例：").append(limit(c.getCaseTitle(), 120)).append("；情境：")
                        .append(limit(c.getScenario(), 500)).append("；風險：")
                        .append(nullToEmpty(c.getRiskLevel())).append("；法規依據：")
                        .append(limit(c.getLegalBasis(), 240));
                if (c.getLawArticle() != null) {
                    text.append("（關聯法條：").append(nullToEmpty(c.getLawArticle().getArticleNo())).append('）');
                }
                text.append("；原因：")
                        .append(limit(c.getReason(), 300)).append("；合規改寫：")
                        .append(limit(c.getSafeRewrite(), 300)).append('\n');
            }
        }
        return text.toString();
    }

    private static Set<String> terms(String source) {
        Set<String> terms = new LinkedHashSet<>();
        Matcher han = HAN_RUN.matcher(source == null ? "" : source);
        while (han.find()) {
            String run = han.group();
            int count = run.codePointCount(0, run.length());
            for (int i = 0; i + 1 < count; i++) {
                int start = run.offsetByCodePoints(0, i);
                int end = run.offsetByCodePoints(start, 2);
                terms.add(run.substring(start, end));
            }
        }
        Matcher latin = LATIN_WORD.matcher(source == null ? "" : source);
        while (latin.find()) terms.add(latin.group().toLowerCase());
        return terms;
    }

    private static int relevanceScore(Set<String> terms, String candidate) {
        if (candidate == null || candidate.isBlank()) return 0;
        int score = 0;
        for (String term : terms) if (candidate.contains(term)) score++;
        return score;
    }

    private static String copyText(CopyText copy) {
        return nullToEmpty(copy.title()) + " " + String.join(" ", copy.bullets() == null ? List.of() : copy.bullets())
                + " " + nullToEmpty(copy.description());
    }

    private static String limit(String value, int max) {
        if (value == null) return "";
        String trimmed = value.strip();
        return trimmed.length() <= max ? trimmed : trimmed.substring(0, max) + "…";
    }

    private static String nullToEmpty(String value) { return value == null ? "" : value; }
}
