package com.example.ABC.copywriting.Controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.example.ABC.copywriting.Dto.CopyTemplateResponse;
import com.example.ABC.copywriting.Dto.CreateCopyTemplateRequest;
import com.example.ABC.copywriting.Dto.UpdateCopyTemplateRequest;
import com.example.ABC.copywriting.Service.CopyTemplateManagementService;
import com.example.ABC.dto.CopyTemplateVersionResponse;

@RestController
@RequestMapping("/templates")
public class CopyTemplateController {

	private final CopyTemplateManagementService copyTemplateManagementService;

    public CopyTemplateController(
            CopyTemplateManagementService copyTemplateManagementService) {
        this.copyTemplateManagementService = copyTemplateManagementService;
    }

    // 查詢模板清單；categoryId 和 channel 都可以不傳
    @GetMapping
    public List<CopyTemplateResponse> getTemplates(
    		@RequestParam(name = "categoryId", required = false) Long categoryId,
    		@RequestParam(name = "channel", required = false) String channel) {
        return copyTemplateManagementService.getTemplates(categoryId, channel);
    }

    // 新增模板
    @PostMapping
    public CopyTemplateResponse createTemplate(
            @RequestBody CreateCopyTemplateRequest request) {
        return copyTemplateManagementService.createTemplate(request);
    }

    // 編輯模板或停用模板
    @PutMapping("/{templateId}")
    public CopyTemplateResponse updateTemplate(
            @PathVariable("templateId") Long templateId,
            @RequestBody UpdateCopyTemplateRequest request) {
        return copyTemplateManagementService.updateTemplate(templateId, request);
    }
    
    @GetMapping("/{templateId}/versions")
    public List<CopyTemplateVersionResponse> getTemplateVersions(
            @PathVariable("templateId") Long templateId) {
        return copyTemplateManagementService.getTemplateVersions(templateId);
    }
}
