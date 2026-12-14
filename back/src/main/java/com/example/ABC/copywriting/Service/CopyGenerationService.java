package com.example.ABC.copywriting.Service;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;

import com.example.ABC.copywriting.Dto.GenerateCopyRequest;
import com.example.ABC.copywriting.Dto.GeneratedCopyResponse;
import com.example.ABC.copywriting.Prompt.CopyPromptBuilder;
import com.example.ABC.copywriting.Repository.CopyRepository;
import com.example.ABC.copywriting.Repository.CopyTemplateRepository;
import com.example.ABC.copywriting.Repository.CopyVersionRepository;
import com.example.ABC.copywriting.Repository.ProductRepository;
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
    
    public CopyGenerationService(ProductRepository productRepository,
    		CopyTemplateRepository copyTemplateRepository,
    		CopyRepository copyRepository,
    		CopyVersionRepository copyVersionRepository,
    		CopyPromptBuilder copyPromptBuilder,
    		OpenRouterClient openRouterClient,
    		LlmCopyContentParser llmCopyContentParser) {
    	this.productRepository=productRepository;
    	this.copyTemplateRepository=copyTemplateRepository;
    	this.copyRepository=copyRepository;
    	this.copyVersionRepository=copyVersionRepository;
    	this.copyPromptBuilder=copyPromptBuilder;
    	this.openRouterClient=openRouterClient;
    	this.llmCopyContentParser=llmCopyContentParser;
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

    private List<String> createDemoBullets(List<String> sellingPoints) {
        List<String> bullets = new ArrayList<>();
        if (sellingPoints != null) {
            bullets.addAll(sellingPoints.stream().limit(3).toList());
        }
        while (bullets.size() < 3) {
            bullets.add("請補充商品賣點");
        }
        return bullets;
    }

    private String createDemoDescription(Product product) {
        return "商品：" + product.getName()
                + "；規格：" + (product.getSpec() == null ? "未提供" : product.getSpec())
                + "；成分：" + (product.getIngredients() == null ? "未提供" : product.getIngredients())
                + "；產地：" + (product.getOrigin() == null ? "未提供" : product.getOrigin());
    }
}
