package com.example.ABC.copywriting;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import com.example.ABC.copywriting.Dto.LlmCopyContent;
import com.example.ABC.copywriting.Service.CopyFormatValidator;
import com.example.ABC.entity.CopyTemplate;

import tools.jackson.databind.json.JsonMapper;

class CopyFormatValidatorTest {
    private final CopyFormatValidator validator = new CopyFormatValidator(JsonMapper.builder().build());

    @Test
    void checksExplicitRules() {
        var template = new CopyTemplate();
        template.setTemplateBody("""
                自然介紹商品，描述分兩段。
                FORMAT_RULES: {"titleMaxChars":4,"bulletMaxChars":5,"descriptionParagraphs":2,"bulletNoEndingPunctuation":true,"forbiddenWords":["極致"]}
                """);
        var invalid = new LlmCopyContent("極致燕麥飲", List.of("燕麥。", "方便攜帶", "原味"), "日常飲用");
        assertEquals(4, validator.validate(template, invalid).size());
        var valid = new LlmCopyContent("燕麥飲", List.of("含燕麥", "方便攜帶", "原味"), "日常飲用\n\n每盒三十顆");
        assertTrue(validator.validate(template, valid).isEmpty());
    }

    @Test
    void legacyTemplateHasNoAdditionalConstraints() {
        var template = new CopyTemplate();
        template.setTemplateBody("使用自然語氣");
        assertTrue(validator.validate(template,
                new LlmCopyContent("燕麥飲", List.of("一", "二", "三"), "商品描述")).isEmpty());
    }

    @Test
    void rejectsInvalidRules() {
        var template = new CopyTemplate();
        template.setTemplateBody("FORMAT_RULES: {\"titleMaxChars\":0}");
        assertThrows(ResponseStatusException.class, () -> validator.validate(template,
                new LlmCopyContent("燕麥飲", List.of("一", "二", "三"), "商品描述")));
    }
}
