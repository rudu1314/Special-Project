package com.example.ABC.copywriting.Service;



import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.example.ABC.copycompliance.compliance.ComplianceCheckService;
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

    private final ProductRepository productRepository;
    private final CopyTemplateRepository copyTemplateRepository;
    private final CopyRepository copyRepository;
    private final CopyVersionRepository copyVersionRepository;
    private final CopyPromptBuilder copyPromptBuilder;
    private final OpenRouterClient openRouterClient;
    private final LlmCopyContentParser llmCopyContentParser;
    private final ComplianceCheckService complianceCheckService;
    
    public CopyGenerationService(ProductRepository productRepository,
    		CopyTemplateRepository copyTemplateRepository,
    		CopyRepository copyRepository,
    		CopyVersionRepository copyVersionRepository,
    		CopyPromptBuilder copyPromptBuilder,
    		OpenRouterClient openRouterClient,
    		LlmCopyContentParser llmCopyContentParser,
    		ComplianceCheckService complianceCheckService) {
    	this.productRepository=productRepository;
    	this.copyTemplateRepository=copyTemplateRepository;
    	this.copyRepository=copyRepository;
    	this.copyVersionRepository=copyVersionRepository;
    	this.copyPromptBuilder=copyPromptBuilder;
    	this.openRouterClient=openRouterClient;
    	this.llmCopyContentParser=llmCopyContentParser;
    this.complianceCheckService=complianceCheckService;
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
        
        CopyText copyText = new CopyText(
                generatedContent.title(),
                generatedContent.bullets(),
                generatedContent.description()
        );

        var findings = complianceCheckService.check(
                categoryId,
                copyText
        );

        boolean hasHighRisk = findings.stream()
                .anyMatch(f -> f.riskLevel() == RiskLevel.HIGH);

        if (hasHighRisk) {
            throw new ResponseStatusException(
            		HttpStatus.UNPROCESSABLE_CONTENT,
                    "生成文案含高風險內容，請重新生成或調整商品資料"
            );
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


    
}
