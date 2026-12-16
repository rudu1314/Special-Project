package com.example.ABC.copywriting.Service;

import java.util.List;


import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.ABC.copywriting.Dto.CopyTemplateResponse;
import com.example.ABC.copywriting.Dto.CreateCopyTemplateRequest;
import com.example.ABC.copywriting.Dto.UpdateCopyTemplateRequest;
import com.example.ABC.copywriting.Repository.CategoryRepository;
import com.example.ABC.copywriting.Repository.CopyTemplateRepository;
import com.example.ABC.entity.Category;
import com.example.ABC.entity.CopyTemplate;




@Service
public class CopyTemplateManagementService {

    private final CopyTemplateRepository copyTemplateRepository;
    private final CategoryRepository categoryRepository;

    public CopyTemplateManagementService(
            CopyTemplateRepository copyTemplateRepository,
            CategoryRepository categoryRepository) {
        this.copyTemplateRepository = copyTemplateRepository;
        this.categoryRepository = categoryRepository;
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

        if (request == null) {
            throw new IllegalArgumentException("新增模板資料不可為空");
        }

        Category category = findCategory(request.categoryId());

        CopyTemplate template = new CopyTemplate();
        template.setCategory(category);
        template.setChannel(request.channel());
        template.setBrandGuide(request.brandGuide());
        template.setTemplateBody(request.templateBody());
        template.setFewShotExamples(request.fewShotExamples());
        template.setVersion(1);
        template.setEnabled(true);

        CopyTemplate savedTemplate = copyTemplateRepository.save(template);

        return toResponse(savedTemplate);
    }

    // 編輯模板；enabled 設為 false 時即停用
    @Transactional
    public CopyTemplateResponse updateTemplate(
            Long templateId,
            UpdateCopyTemplateRequest request) {

        if (request == null) {
            throw new IllegalArgumentException("更新模板資料不可為空");
        }

        CopyTemplate template = copyTemplateRepository.findById(templateId)
                .orElseThrow(() ->
                        new IllegalArgumentException("找不到此模板"));

        Category category = findCategory(request.categoryId());

        template.setCategory(category);
        template.setChannel(request.channel());
        template.setBrandGuide(request.brandGuide());
        template.setTemplateBody(request.templateBody());
        template.setFewShotExamples(request.fewShotExamples());

        if (request.enabled() != null) {
            template.setEnabled(request.enabled());
        }

        CopyTemplate savedTemplate = copyTemplateRepository.save(template);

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
}