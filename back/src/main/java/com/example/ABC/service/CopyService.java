
package com.example.ABC.service;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.time.LocalDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import com.example.ABC.entity.User;
import com.example.ABC.repository.UserRepository;
import com.example.ABC.dto.CopyCheckResponse;
import com.example.ABC.dto.CopyListResponse;
import com.example.ABC.dto.CopyRequest;
import com.example.ABC.dto.CopyVersionResponse;
import com.example.ABC.copycompliance.compliance.ComplianceField;
import com.example.ABC.entity.ComplianceFinding;
import com.example.ABC.entity.ComplianceRule;
import com.example.ABC.entity.Copy;
import com.example.ABC.entity.CopyVersion;
import com.example.ABC.entity.Product;
import com.example.ABC.repository.CopyRepository;
import com.example.ABC.repository.CopyVersionRepository;
import com.example.ABC.repository.ComplianceFindingRepository;
import com.example.ABC.repository.ComplianceRuleRepository;
import com.example.ABC.repository.ProductRepository;

@Service
@Transactional
public class CopyService {

    private final CopyRepository copyRepository;
    private final CopyVersionRepository copyVersionRepository;
    private final ComplianceFindingRepository findingRepository;
    private final ComplianceRuleRepository ruleRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    
    public CopyService(
            CopyRepository copyRepository,
            CopyVersionRepository copyVersionRepository,
            ComplianceFindingRepository findingRepository,
            ComplianceRuleRepository ruleRepository,
            ProductRepository productRepository,
            UserRepository userRepository) {

        this.copyRepository = copyRepository;
        this.copyVersionRepository = copyVersionRepository;
        this.findingRepository = findingRepository;
        this.ruleRepository = ruleRepository;
        this.productRepository = productRepository;
        this.userRepository = userRepository;
    }

    // 查詢所有商品文案
    @Transactional(readOnly = true)
    public List<Copy> getAllCopies() {
        return copyRepository.findAll();
    }

 // 提供前端使用的文案清單
    @Transactional(readOnly = true)
    public List<CopyListResponse> getCopyList() {

        return copyRepository.findAll().stream()
                .map(copy -> {

                    CopyVersion version = copyVersionRepository
                            .findByCopyIdAndVersionNo(
                                    copy.getId(),
                                    copy.getCurrentVersion())
                            .orElse(null);

                    // 取得送審人姓名
                    String submittedByName =
                            copy.getSubmittedBy() != null
                                    ? copy.getSubmittedBy().getName()
                                    : null;

                    // 計算目前版本的中風險數量
                    Long mediumRiskCount = version != null
                            ? findingRepository.countByCopyVersion_IdAndRiskLevel(
                                    version.getId(), "MEDIUM")
                            : 0L;

                    return new CopyListResponse(
                            copy.getId(),
                            copy.getProduct().getName(),
                            version != null ? version.getTitle() : "",
                            copy.getStatus(),
                            copy.getCurrentVersion(),
                            copy.getUpdatedAt(),
                            submittedByName,
                            copy.getSubmittedAt(),
                            mediumRiskCount
                    );
                })
                .toList();
    }

    // 根據 ID 查詢商品文案
    @Transactional(readOnly = true)
    public Copy getCopyById(Long id) {
        return copyRepository.findById(id)
                .orElseThrow(() ->
                        new RuntimeException("找不到商品文案"));
    }

    // 取得指定文案的目前版本
    @Transactional(readOnly = true)
    public CopyVersionResponse getCurrentVersionResponse(Long id) {

        Copy copy = getCopyById(id);

        CopyVersion version = getCurrentVersion(copy);

        CopyVersionResponse response = new CopyVersionResponse();

        response.setCopyId(copy.getId());
        response.setProductId(copy.getProduct().getId());
        response.setVersionNo(version.getVersionNo());
        response.setTitle(version.getTitle());
        response.setBullets(version.getBullets());
        response.setDescription(version.getDescription());
        response.setCreatedAt(version.getCreatedAt());

        return response;
    }
 // 查詢指定文案的所有版本
    @Transactional(readOnly = true)
    public List<CopyVersionResponse> getAllVersions(Long id) {

        Copy copy = getCopyById(id);

        return copyVersionRepository
                .findByCopyIdOrderByVersionNoAsc(id)
                .stream()
                .map(version -> {
                    CopyVersionResponse response = new CopyVersionResponse();

                    response.setCopyId(copy.getId());
                    response.setProductId(copy.getProduct().getId());
                    response.setVersionNo(version.getVersionNo());
                    response.setTitle(version.getTitle());
                    response.setBullets(version.getBullets());
                    response.setDescription(version.getDescription());
                    response.setCreatedAt(version.getCreatedAt());

                    return response;
                })
                .toList();
    }
    // 新增商品文案，同時建立第 1 版
    public Copy createCopy(CopyRequest request) {

        if (request.getProductId() == null) {
            throw new IllegalArgumentException("請選擇商品");
        }

        if (request.getSource() == null
                || request.getSource().isBlank()) {
            throw new IllegalArgumentException("文案來源不可為空");
        }

        Product product = productRepository.findById(
                request.getProductId())
                .orElseThrow(() ->
                        new RuntimeException("找不到指定商品"));

        Copy copy = new Copy();
        copy.setProduct(product);
        copy.setSource(request.getSource());
        copy.setStatus("DRAFT");
        copy.setCurrentVersion(1);

        copy = copyRepository.save(copy);

        CopyVersion version = new CopyVersion();
        version.setCopy(copy);
        version.setVersionNo(1);
        version.setTitle(request.getTitle());
        version.setBullets(request.getBullets());
        version.setDescription(request.getDescription());

        copyVersionRepository.save(version);

        return copy;
    }

    // 修改商品文案，每次修改都建立新版本
    public Copy updateCopy(Long id, CopyRequest request) {

        Copy copy = getCopyById(id);

        if (!"DRAFT".equals(copy.getStatus())
                && !"REJECTED".equals(copy.getStatus())
                && !"CHECKED".equals(copy.getStatus())) {

            throw new IllegalStateException(
                    "只有草稿、檢核完成或退回的文案才能修改");
        }

        if (request.getProductId() == null) {
            throw new IllegalArgumentException("請選擇商品");
        }

        Product product = productRepository.findById(
                request.getProductId())
                .orElseThrow(() ->
                        new RuntimeException("找不到指定商品"));

        int newVersionNo = copy.getCurrentVersion() + 1;

        CopyVersion version = new CopyVersion();
        version.setCopy(copy);
        version.setVersionNo(newVersionNo);
        version.setTitle(request.getTitle());
        version.setBullets(request.getBullets());
        version.setDescription(request.getDescription());

        copyVersionRepository.save(version);

        copy.setProduct(product);
        copy.setCurrentVersion(newVersionNo);
        copy.setStatus("DRAFT");

        return copyRepository.save(copy);
    }

    // 取得目前文案版本
    private CopyVersion getCurrentVersion(Copy copy) {

        return copyVersionRepository
                .findByCopyIdAndVersionNo(
                        copy.getId(),
                        copy.getCurrentVersion())
                .orElseThrow(() ->
                        new RuntimeException("找不到目前的文案版本"));
    }

    // 檢查單一欄位的法規規則
    private void checkField(
            CopyVersion version,
            String text,
            ComplianceField field,
            Integer bulletIndex,
            List<ComplianceRule> rules) {

        if (text == null || text.isBlank()) {
            return;
        }

        for (ComplianceRule rule : rules) {

            String rulePattern = rule.getPattern();

            if (rulePattern == null || rulePattern.isEmpty()) {
                continue;
            }

            Pattern pattern;

            try {
                if ("REGEX".equalsIgnoreCase(rule.getMatchType())) {
                    pattern = Pattern.compile(rulePattern);
                } else if ("KEYWORD".equalsIgnoreCase(rule.getMatchType())) {
                    pattern = Pattern.compile(Pattern.quote(rulePattern));
                } else {
                    continue;
                }
            } catch (Exception e) {
                continue;
            }

            Matcher matcher = pattern.matcher(text);

            while (matcher.find()) {

                ComplianceFinding finding = new ComplianceFinding();

                finding.setCopyVersion(version);
                finding.setRule(rule);
                finding.setDetector("RULE");

                

                finding.setMatchedText(matcher.group());
                finding.setStartPos(matcher.start());
                finding.setEndPos(matcher.end());

                finding.setRiskLevel(rule.getRiskLevel());
              
                finding.setReason(rule.getReason());
                finding.setSuggestion(rule.getSuggestion());
                finding.setResolved(false);

                findingRepository.save(finding);
            }
        }
    }

    // 執行商品文案法規檢核
    public CopyCheckResponse checkCompliance(Long id) {

        Copy copy = getCopyById(id);
        CopyVersion version = getCurrentVersion(copy);

        // 只刪除目前版本的舊檢核結果
        List<ComplianceFinding> oldFindings =
                findingRepository.findByCopyVersion_Copy_Id(id);

        for (ComplianceFinding finding : oldFindings) {
            if (finding.getCopyVersion().getId()
                    .equals(version.getId())) {
                findingRepository.delete(finding);
            }
        }

        // 取得商品類別的啟用規則
        Long categoryId = copy.getProduct()
                .getCategory().getId();

        List<ComplianceRule> rules =
                ruleRepository.findByEnabledTrueAndCategoryId(categoryId);

        // 檢查標題
        checkField(
                version,
                version.getTitle(),
                ComplianceField.TITLE,
                null,
                rules
        );

        // 檢查每一項賣點
        if (version.getBullets() != null) {
            for (int i = 0; i < version.getBullets().size(); i++) {

                checkField(
                        version,
                        version.getBullets().get(i),
                        ComplianceField.BULLET,
                        i,
                        rules
                );
            }
        }

        // 檢查商品描述
        checkField(
                version,
                version.getDescription(),
                ComplianceField.DESCRIPTION,
                null,
                rules
        );

        // 計算目前版本的高風險數量
        long highRiskCount =
                findingRepository.countByCopyVersion_IdAndRiskLevel(
                        version.getId(), "HIGH");

        if (highRiskCount == 0) {
            copy.setStatus("CHECKED");
        } else {
            copy.setStatus("DRAFT");
        }

        copyRepository.save(copy);

        // 整理檢核結果回傳前端
        return getCopyCheckResponse(copy, version);
    }
 // 查詢指定版本的法規檢核結果（FR-10）
    @Transactional(readOnly = true)
    public CopyCheckResponse getVersionCheckResult(
            Long copyId, Integer versionNo) {

        Copy copy = getCopyById(copyId);

        CopyVersion version = copyVersionRepository
                .findByCopyIdAndVersionNo(copyId, versionNo)
                .orElseThrow(() ->
                        new RuntimeException("找不到指定的文案版本"));

        return getCopyCheckResponse(copy, version);
    }
    // 整理法規檢核結果
    private CopyCheckResponse getCopyCheckResponse(
            Copy copy,
            CopyVersion version) {

        List<ComplianceFinding> findings =
                findingRepository.findByCopyVersion_Copy_Id(copy.getId())
                        .stream()
                        .filter(f -> f.getCopyVersion().getId()
                                .equals(version.getId()))
                        .toList();

        List<CopyCheckResponse.FindingResponse> results =
                findings.stream()
                        .map(f -> new CopyCheckResponse.FindingResponse(
                                f.getMatchedText(),
                                f.getStartPos() == null ? 0 : f.getStartPos(),
                                f.getEndPos() == null ? 0 : f.getEndPos(),
                                f.getRiskLevel(),
                                f.getReason(),
                                f.getSuggestion()
                        ))
                        .toList();

        long high = findings.stream()
                .filter(f -> "HIGH".equalsIgnoreCase(f.getRiskLevel()))
                .count();

        long medium = findings.stream()
                .filter(f -> "MEDIUM".equalsIgnoreCase(f.getRiskLevel()))
                .count();

        long low = findings.stream()
                .filter(f -> "LOW".equalsIgnoreCase(f.getRiskLevel())
                        || "HINT".equalsIgnoreCase(f.getRiskLevel()))
                .count();

        return new CopyCheckResponse(
                copy.getId(),
                version.getVersionNo(),
                copy.getStatus(),
                high,
                medium,
                low,
                results
        );
    }

 // 送審前檢查目前版本的高風險項目
    public Copy submitForReview(Long id) {

        Copy copy = getCopyById(id);
        CopyVersion version = getCurrentVersion(copy);

        long highRiskCount =
                findingRepository.countByCopyVersion_IdAndRiskLevel(
                        version.getId(), "HIGH");

        if (highRiskCount > 0) {
            throw new IllegalStateException(
                    "尚有高風險法規項目，無法送審");
        }

        if (!"CHECKED".equals(copy.getStatus())
                && !"REJECTED".equals(copy.getStatus())) {
            throw new IllegalStateException(
                    "目前文案狀態不允許送審");
        }

        // 取得目前登入者
        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null
                || !authentication.isAuthenticated()
                || "anonymousUser".equals(authentication.getName())) {
            throw new IllegalStateException("請先登入才能送審");
        }

        // 使用 JWT 中的 Email 查詢使用者
        String email = authentication.getName();

        User user = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new RuntimeException("找不到目前登入的使用者"));

        // 記錄送審人及送審時間
        copy.setSubmittedBy(user);
        copy.setSubmittedAt(LocalDateTime.now());
        copy.setStatus("SUBMITTED");

        return copyRepository.save(copy);
    }
}
