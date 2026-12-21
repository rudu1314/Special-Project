package com.example.ABC.copywriting.Dto;

import java.util.List;

import com.example.ABC.entity.Category;

public record UpdateCopyTemplateRequest(
        Long categoryId,
        String channel,
        String brandGuide,
        String templateBody,
        List<String> fewShotExamples,
        Boolean enabled) {
}
