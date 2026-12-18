package com.example.ABC.copywriting.Dto;

import java.util.List;

public record CreateCopyTemplateRequest( 
		Long categoryId,
        String channel,
        String brandGuide,
        String templateBody,
        List<String> fewShotExamples) {

}
