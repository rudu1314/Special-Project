package com.example.ABC.copywriting.Service;

import java.util.ArrayList;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import com.example.ABC.copywriting.Dto.LlmCopyContent;
import com.example.ABC.entity.CopyTemplate;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

@Component
public class CopyFormatValidator {
    private static final String PREFIX = "FORMAT_RULES:";
    private final JsonMapper mapper;

    public CopyFormatValidator(JsonMapper mapper) {
        this.mapper = mapper;
    }

    public record FormatRules(Integer titleMaxChars, Integer bulletMaxChars,
            Integer descriptionParagraphs, Boolean bulletNoEndingPunctuation,
            List<String> forbiddenWords) {}

    public List<String> validate(CopyTemplate template, LlmCopyContent content) {
        FormatRules rules = readRules(template.getTemplateBody());
        List<String> issues = new ArrayList<>();
        if (rules == null) return issues;

        if (rules.titleMaxChars() != null && length(content.title()) > rules.titleMaxChars()) {
            issues.add("標題不可超過 " + rules.titleMaxChars() + " 字");
        }
        for (int i = 0; i < content.bullets().size(); i++) {
            String bullet = content.bullets().get(i);
            if (rules.bulletMaxChars() != null && length(bullet) > rules.bulletMaxChars()) {
                issues.add("賣點 " + (i + 1) + " 不可超過 " + rules.bulletMaxChars() + " 字");
            }
            if (Boolean.TRUE.equals(rules.bulletNoEndingPunctuation())
                    && bullet.stripTrailing().matches("(?s).*[。！？!?；;，,、.]$")) {
                issues.add("賣點 " + (i + 1) + " 結尾不可加標點");
            }
        }
        if (rules.descriptionParagraphs() != null) {
            int paragraphs = content.description().strip().split("\\R\\s*\\R").length;
            if (paragraphs != rules.descriptionParagraphs()) {
                issues.add("描述必須為 " + rules.descriptionParagraphs() + " 段，段落以空白行分隔");
            }
        }
        if (rules.forbiddenWords() != null) {
            String all = content.title() + "\n" + String.join("\n", content.bullets())
                    + "\n" + content.description();
            for (String word : rules.forbiddenWords()) {
                if (word != null && !word.isBlank() && all.contains(word)) {
                    issues.add("不可使用模板禁用詞：" + word);
                }
            }
        }
        return issues;
    }

    private int length(String value) {
        return value.codePointCount(0, value.length());
    }

    private FormatRules readRules(String body) {
        if (body == null) return null;
        List<String> lines = body.lines().map(String::strip)
                .filter(line -> line.startsWith(PREFIX)).toList();
        if (lines.isEmpty()) return null;
        if (lines.size() != 1) throw invalidRules();
        try {
            FormatRules rules = mapper.readerFor(FormatRules.class)
                    .with(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                    .readValue(lines.get(0).substring(PREFIX.length()).strip());
            if (rules == null || invalid(rules.titleMaxChars()) || invalid(rules.bulletMaxChars())
                    || invalid(rules.descriptionParagraphs())) throw invalidRules();
            return rules;
        } catch (JacksonException ex) {
            throw invalidRules();
        }
    }

    private boolean invalid(Integer value) {
        return value != null && value <= 0;
    }

    private ResponseStatusException invalidRules() {
        return new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT,
                "模板 FORMAT_RULES 設定格式不正確，請管理員檢查模板");
    }
}
