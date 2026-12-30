package com.example.ABC.copywriting.Service;

import java.util.List;

import org.springframework.stereotype.Service;

import com.example.ABC.copycompliance.compliance.ComplianceFinding;
import com.example.ABC.copywriting.Dto.LlmCopyContent;
import com.example.ABC.copywriting.Prompt.CopyPromptBuilder;
import com.example.ABC.entity.CopyTemplate;
import com.example.ABC.entity.Product;

@Service
public class CopyRewriteService {

    private final CopyPromptBuilder promptBuilder;
    private final OpenRouterClient client;

    public CopyRewriteService(CopyPromptBuilder promptBuilder, OpenRouterClient client) {
        this.promptBuilder = promptBuilder;
        this.client = client;
    }

    public OpenRouterClient.GenerationResult rewrite(Product product, CopyTemplate template,
            LlmCopyContent content, List<ComplianceFinding> findings, List<String> formatIssues) {
        return client.generate(promptBuilder.buildRewrite(product, template, content, findings, formatIssues));
    }
}
