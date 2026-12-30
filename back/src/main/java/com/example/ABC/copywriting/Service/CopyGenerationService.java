package com.example.ABC.copywriting.Service;



import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.example.ABC.copycompliance.compliance.ComplianceCheckService;
import com.example.ABC.copycompliance.compliance.ComplianceFinding;
import com.example.ABC.copycompliance.compliance.CopyText;
import com.example.ABC.copycompliance.compliance.RiskLevel;
import com.example.ABC.copywriting.Dto.GenerateCopyRequest;
import com.example.ABC.copywriting.Dto.GeneratedCopyResponse;
import com.example.ABC.copywriting.Prompt.CopyPromptBuilder;
import com.example.ABC.repository.CopyRepository;
import com.example.ABC.repository.CopyVersionRepository;
import com.example.ABC.repository.ProductRepository;
import com.example.ABC.copywriting.Repository.CopyTemplateRepository;


import com.example.ABC.entity.Copy;
import com.example.ABC.entity.CopyVersion;
import com.example.ABC.entity.Product;

import jakarta.transaction.Transactional;


@Service
public class CopyGenerationService {

    private static final int MAX_REWRITES = 2;
    private final ProductRepository productRepository;
    private final CopyTemplateRepository copyTemplateRepository;
    private final CopyRepository copyRepository;
    private final CopyVersionRepository copyVersionRepository;
    private final CopyPromptBuilder copyPromptBuilder;
    private final OpenRouterClient openRouterClient;
    private final LlmCopyContentParser llmCopyContentParser;
    private final ComplianceCheckService complianceCheckService;
    private final CopyRewriteService copyRewriteService;
    private final CopyFormatValidator copyFormatValidator;
    
    public CopyGenerationService(ProductRepository productRepository,
            CopyTemplateRepository copyTemplateRepository,
            CopyRepository copyRepository,
            CopyVersionRepository copyVersionRepository,
            CopyPromptBuilder copyPromptBuilder,
            OpenRouterClient openRouterClient,
            LlmCopyContentParser llmCopyContentParser,
            ComplianceCheckService complianceCheckService,
            CopyRewriteService copyRewriteService,
            CopyFormatValidator copyFormatValidator) {
    	this.productRepository=productRepository;
    	this.copyTemplateRepository=copyTemplateRepository;
    	this.copyRepository=copyRepository;
    	this.copyVersionRepository=copyVersionRepository;
    	this.copyPromptBuilder=copyPromptBuilder;
    	this.openRouterClient=openRouterClient;
    	this.llmCopyContentParser=llmCopyContentParser;
    this.complianceCheckService=complianceCheckService;
        this.copyRewriteService = copyRewriteService;
        this.copyFormatValidator = copyFormatValidator;
    }
    
    @Transactional
    public GeneratedCopyResponse generate(GenerateCopyRequest request) {
        
        Product product = productRepository.findById(request.productId())
                .orElseThrow(() -> new IllegalArgumentException("找不到商品"));

    
        var categoryId = product.getCategory().getId();
        var template = copyTemplateRepository
                .findFirstByCategory_IdAndChannelAndEnabledTrueOrderByVersionDesc(
                        categoryId,
                        request.channel())
                .orElseThrow(() -> new IllegalArgumentException(
                        "找不到此商品類別與通路的啟用模板"));

       
        String prompt =copyPromptBuilder.build(product, template);
        
        OpenRouterClient.GenerationResult llmResult =
        openRouterClient.generate(prompt);
        
        var generatedContent =
        llmCopyContentParser.parse(llmResult.content());
        var formatIssues = copyFormatValidator.validate(template, generatedContent);
        
        var findings = complianceCheckService.check(
                categoryId,
                new CopyText(generatedContent.title(), generatedContent.bullets(),
                        generatedContent.description())
        );

        for (int attempt = 0; (hasBlockingFindings(findings) || !formatIssues.isEmpty())
                && attempt < MAX_REWRITES; attempt++) {
            var rewrite = copyRewriteService.rewrite(product, template, generatedContent, findings, formatIssues);
            try {
                generatedContent = llmCopyContentParser.parse(rewrite.content());
            } catch (IllegalStateException ex) {
                if (attempt == MAX_REWRITES - 1) {
                    throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                            "模型改寫結果格式不正確，請稍後再試", ex);
                }
                continue;
            }
            llmResult = rewrite;
            formatIssues = copyFormatValidator.validate(template, generatedContent);
            findings = complianceCheckService.check(categoryId,
                    new CopyText(generatedContent.title(), generatedContent.bullets(),
                            generatedContent.description()));
        }

        if (hasBlockingFindings(findings)) {
            throw new ResponseStatusException(
            		HttpStatus.UNPROCESSABLE_CONTENT,
                    "自動改寫後仍有風險內容，請稍後重試或調整商品資料"
            );
        }
        if (!formatIssues.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT,
                    "文案尚未符合模板格式：" + String.join("；", formatIssues));
        }
        
        
        // 4. 建立文案主表。save 後可取得資料庫產生的 copyId。
        Copy copy = new Copy();
        copy.setProduct(product);
        copy.setSource("GENERATED");
        copy.setStatus("DRAFT");
        copy.setCurrentVersion(1);
        Copy savedCopy = copyRepository.save(copy);

        // 5. 將本次生成內容存為第 1 版，並記錄所用模板。
        CopyVersion version = new CopyVersion();
        version.setCopy(savedCopy);
        version.setVersionNo(1);
        version.setTitle(generatedContent.title());
        version.setBullets(generatedContent.bullets());
        version.setDescription(generatedContent.description());
        version.setTemplate(template);
        version.setLlmModel(llmResult.model());
        CopyVersion savedVersion = copyVersionRepository.save(version);

        // 6. 回傳 API 結果，不直接回傳 JPA Entity。
        return new GeneratedCopyResponse(
                savedCopy.getId(),
                savedVersion.getVersionNo(),
                savedVersion.getTitle(),
                savedVersion.getBullets(),
                savedVersion.getDescription());
    }

    private boolean hasBlockingFindings(List<ComplianceFinding> findings) {
        return findings.stream().anyMatch(f -> f.riskLevel() == RiskLevel.HIGH
                || f.riskLevel() == RiskLevel.MEDIUM);
    }


    
}
