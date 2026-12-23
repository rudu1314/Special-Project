package com.example.ABC.dto;



import java.time.LocalDateTime;
import java.util.List;

public record CopyTemplateVersionResponse(
        Long id,
        Long templateId,
        Long categoryId,
        String categoryCode,
        String categoryName,
        Integer versionNo,
        String channel,
        String brandGuide,
        String templateBody,
        List<String> fewShotExamples,
        LocalDateTime createdAt) {
}
