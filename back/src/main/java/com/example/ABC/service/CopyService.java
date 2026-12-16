
package com.example.ABC.service;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.ABC.dto.CopyRequest;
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

    public CopyService(
            CopyRepository copyRepository,
            CopyVersionRepository copyVersionRepository,
            ComplianceFindingRepository findingRepository,
            ComplianceRuleRepository ruleRepository,
            ProductRepository productRepository) {

        this.copyRepository = copyRepository;
        this.copyVersionRepository = copyVersionRepository;
        this.findingRepository = findingRepository;
        this.ruleRepository = ruleRepository;
        this.productRepository = productRepository;
    }

    // 查詢所有商品文案
    @Transactional(readOnly = true)
    public List<Copy> getAllCopies() {
        return copyRepository.findAll();
    }

    // 根據 ID 查詢商品文案
    @Transactional(readOnly = true)
    public Copy getCopyById(Long id) {
        return copyRepository.findById(id)
                .orElseThrow(() ->
                        new RuntimeException("找不到商品文案"));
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
                && !"REJECTED".equals(copy.getStatus())) {
            throw new IllegalStateException(
                    "只有草稿或退回的文案才能修改");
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

    // 組合目前版本的文案內容
    private String buildContent(
            Copy copy, CopyVersion version) {

        StringBuilder content = new StringBuilder();

        Product product = copy.getProduct();

        if (product != null && product.getName() != null) {
            content.append(product.getName()).append("\n");
        }

        if (version.getTitle() != null) {
            content.append(version.getTitle()).append("\n");
        }

        if (version.getBullets() != null) {
            for (String bullet : version.getBullets()) {
                if (bullet != null) {
                    content.append(bullet).append("\n");
                }
            }
        }

        if (version.getDescription() != null) {
            content.append(version.getDescription()).append("\n");
        }

        return content.toString();
    }

    // 執行商品文案法規檢核
    public Copy checkCompliance(Long id) {

        Copy copy = getCopyById(id);
        CopyVersion version = getCurrentVersion(copy);

        // 只清除目前版本之前的檢核結果
        List<ComplianceFinding> oldFindings =
                findingRepository.findByCopyVersion_Copy_Id(id);

        for (ComplianceFinding finding : oldFindings) {
            if (finding.getCopyVersion().getId()
                    .equals(version.getId())) {
                findingRepository.delete(finding);
            }
        }

        String content = buildContent(copy, version);

        Long categoryId = copy.getProduct()
                .getCategory().getId();

        List<ComplianceRule> rules =
                ruleRepository.findByEnabledTrueAndCategoryId(
                        categoryId);

        for (ComplianceRule rule : rules) {

            String rulePattern = rule.getPattern();

            if (rulePattern == null || rulePattern.isEmpty()) {
                continue;
            }

            Matcher matcher;

            try {
                if ("REGEX".equalsIgnoreCase(rule.getMatchType())) {
                    matcher = Pattern.compile(rulePattern)
                            .matcher(content);

                } else if ("KEYWORD".equalsIgnoreCase(
                        rule.getMatchType())) {

                    matcher = Pattern.compile(
                            Pattern.quote(rulePattern))
                            .matcher(content);

                } else {
                    continue;
                }

            } catch (Exception e) {
                continue;
            }

            while (matcher.find()) {

                ComplianceFinding finding =
                        new ComplianceFinding();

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

        long highRiskCount =
                findingRepository.countByCopyVersion_IdAndRiskLevel(
                        version.getId(), "HIGH");

        if (highRiskCount == 0) {
            copy.setStatus("CHECKED");
        } else {
            copy.setStatus("DRAFT");
        }

        return copyRepository.save(copy);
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

        copy.setStatus("SUBMITTED");
        
        return copyRepository.save(copy);
    }
}
