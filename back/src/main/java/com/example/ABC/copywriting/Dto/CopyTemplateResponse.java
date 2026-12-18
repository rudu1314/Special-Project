package com.example.ABC.copywriting.Dto;

import java.util.List;

import com.example.ABC.entity.Category;

public record CopyTemplateResponse(Long id,
        Long categoryId,
        String categoryCode,
        String categoryName,
        String channel,
        String brandGuide,
        String templateBody,
        List<String> fewShotExamples,
        Integer version,
        Boolean enabled) {

}
