package com.example.ABC.copywriting.Service;

import java.util.List;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.ABC.copywriting.Dto.CopyTemplateResponse;
import com.example.ABC.copywriting.Dto.CreateCopyTemplateRequest;
import com.example.ABC.copywriting.Dto.UpdateCopyTemplateRequest;

import com.example.ABC.copywriting.Repository.CopyTemplateRepository;
import com.example.ABC.dto.CopyTemplateVersionResponse;
import com.example.ABC.entity.Category;
import com.example.ABC.entity.CopyTemplate;
import com.example.ABC.entity.CopyTemplateVersion;
import com.example.ABC.repository.CategoryRepository;
import com.example.ABC.repository.CopyTemplateVersionRepository;




@Service
public class CopyTemplateManagementService {

    private final CopyTemplateRepository copyTemplateRepository;
    private final CategoryRepository categoryRepository;
    private final CopyTemplateVersionRepository copyTemplateVersionRepository;

    public CopyTemplateManagementService(
            CopyTemplateRepository copyTemplateRepository,
            CategoryRepository categoryRepository,
            CopyTemplateVersionRepository copyTemplateVersionRepository) {
        this.copyTemplateRepository = copyTemplateRepository;
        this.categoryRepository = categoryRepository;
        this.copyTemplateVersionRepository=copyTemplateVersionRepository;
    }

    // 查詢模板；categoryId 和 channel 都可省略
    @Transactional
    public List<CopyTemplateResponse> getTemplates(
            Long categoryId,
            String channel) {

        return copyTemplateRepository.findAll()
                .stream()
                .filter(template ->
                        categoryId == null
                                || template.getCategory().getId().equals(categoryId))
                .filter(template ->
                        channel == null
                                || channel.isBlank()
                                || template.getChannel().equalsIgnoreCase(channel))
                .map(this::toResponse)
                .toList();
    }

    // 新增模板
    @Transactional
    public CopyTemplateResponse createTemplate(
            CreateCopyTemplateRequest request) {

    	if (request == null
    	        || request.channel() == null
    	        || request.channel().isBlank()
    	        || request.templateBody() == null
    	        || request.templateBody().isBlank()) {
    	    throw new IllegalArgumentException("請填寫通路與模板內容");
    	}

        Category category = findCategory(request.categoryId());
        
        String channel = request.channel().trim().toUpperCase(java.util.Locale.ROOT);

       
        disableOtherTemplates(category.getId(), channel, null);

        CopyTemplate template = new CopyTemplate();
        template.setCategory(category);
        template.setChannel(channel);
        template.setBrandGuide(request.brandGuide());
        template.setTemplateBody(request.templateBody());
        template.setFewShotExamples(request.fewShotExamples());
        template.setVersion(1);
        template.setEnabled(true);

        CopyTemplate savedTemplate = copyTemplateRepository.save(template);
        saveVersionSnapshot(savedTemplate);

        return toResponse(savedTemplate);
    }

    // 編輯模板；enabled 設為 false 時即停用
    @Transactional
    public CopyTemplateResponse updateTemplate(
            Long templateId,
            UpdateCopyTemplateRequest request) {

    	if (request == null
    	        || request.channel() == null
    	        || request.channel().isBlank()
    	        || request.templateBody() == null
    	        || request.templateBody().isBlank()) {
    	    throw new IllegalArgumentException("請填寫通路與模板內容");
    	}

        CopyTemplate template = copyTemplateRepository.findById(templateId)
                .orElseThrow(() ->
                        new IllegalArgumentException("找不到此模板"));
        
        

        Category category = findCategory(request.categoryId());
        String channel = request.channel().trim().toUpperCase(java.util.Locale.ROOT);

       
        if (copyTemplateVersionRepository
                .findByTemplate_IdOrderByVersionNoDesc(templateId)
                .isEmpty()) {
            saveVersionSnapshot(template);
        }

        boolean contentChanged =
                !Objects.equals(template.getCategory().getId(), category.getId())
                || !Objects.equals(template.getChannel(), channel)
                || !Objects.equals(template.getBrandGuide(), request.brandGuide())
                || !Objects.equals(template.getTemplateBody(), request.templateBody())
                || !Objects.equals(
                        template.getFewShotExamples(),
                        request.fewShotExamples());
        
        boolean enabled = request.enabled() != null
                ? request.enabled()
                : Boolean.TRUE.equals(template.getEnabled());

        // 如果這筆模板將被啟用，先停用其他相同條件的模板
        if (enabled) {
            disableOtherTemplates(
                    category.getId(),
                    channel,
                    templateId);
        }

        if (contentChanged) {
            int currentVersion =
                    template.getVersion() == null ? 0 : template.getVersion();
            template.setVersion(currentVersion + 1);
        }

        template.setCategory(category);
        template.setChannel(channel);
        template.setBrandGuide(request.brandGuide());
        template.setTemplateBody(request.templateBody());
        template.setFewShotExamples(request.fewShotExamples());

        if (request.enabled() != null) {
            template.setEnabled(request.enabled());
        }

        CopyTemplate savedTemplate = copyTemplateRepository.save(template);

        if (contentChanged) {
            saveVersionSnapshot(savedTemplate);
        }

        return toResponse(savedTemplate);
    }

    private Category findCategory(Long categoryId) {
        if (categoryId == null) {
            throw new IllegalArgumentException("商品類別 ID 不可為空");
        }

        return categoryRepository.findById(categoryId)
                .orElseThrow(() ->
                        new IllegalArgumentException("找不到此商品類別"));
    }

    private CopyTemplateResponse toResponse(CopyTemplate template) {
        Category category = template.getCategory();

        return new CopyTemplateResponse(
                template.getId(),
                category.getId(),
                category.getCode(),
                category.getName(),
                template.getChannel(),
                template.getBrandGuide(),
                template.getTemplateBody(),
                template.getFewShotExamples(),
                template.getVersion(),
                template.getEnabled()
        );
    }
    
    private void saveVersionSnapshot(CopyTemplate template) {
        CopyTemplateVersion snapshot = new CopyTemplateVersion();

        snapshot.setTemplate(template);
        snapshot.setCategory(template.getCategory());
        snapshot.setVersionNo(template.getVersion());
        snapshot.setChannel(template.getChannel());
        snapshot.setBrandGuide(template.getBrandGuide());
        snapshot.setTemplateBody(template.getTemplateBody());
        snapshot.setFewShotExamples(template.getFewShotExamples());

        copyTemplateVersionRepository.save(snapshot);
    }
    
    
    @Transactional(readOnly = true)
    public List<CopyTemplateVersionResponse> getTemplateVersions(Long templateId) {
        if (!copyTemplateRepository.existsById(templateId)) {
            throw new IllegalArgumentException("找不到此模板");
        }

        return copyTemplateVersionRepository
                .findByTemplate_IdOrderByVersionNoDesc(templateId)
                .stream()
                .map(version -> new CopyTemplateVersionResponse(
                        version.getId(),
                        version.getTemplate().getId(),
                        version.getCategory().getId(),
                        version.getCategory().getCode(),
                        version.getCategory().getName(),
                        version.getVersionNo(),
                        version.getChannel(),
                        version.getBrandGuide(),
                        version.getTemplateBody(),
                        version.getFewShotExamples(),
                        version.getCreatedAt()))
                .toList();
        
        
    }
    
    private void disableOtherTemplates(
            Long categoryId,
            String channel,
            Long excludeId) {

        List<CopyTemplate> templates = copyTemplateRepository
                .findByCategory_IdAndChannelIgnoreCaseAndEnabledTrue(
                        categoryId, channel);

        for (CopyTemplate template : templates) {

            if (!Objects.equals(template.getId(), excludeId)) {
                template.setEnabled(false);
            }
        }
    }
    
}