package com.example.ABC.copywriting.Service;

import java.util.List;

import org.springframework.stereotype.Component;

import com.example.ABC.copywriting.Dto.LlmCopyContent;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

@Component
public class LlmCopyContentParser {

    private final JsonMapper jsonMapper;

    public LlmCopyContentParser(JsonMapper jsonMapper) {
        this.jsonMapper = jsonMapper;
    }

    public LlmCopyContent parse(String rawContent) {
        if (rawContent == null || rawContent.isBlank()) {
            throw new IllegalStateException("模型沒有回傳文案內容");
        }

        String json = removeMarkdownCodeFence(rawContent);

        try {
            LlmCopyContent content =
                    jsonMapper.readValue(json, LlmCopyContent.class);

            validate(content);
            return content;

        } catch (JacksonException e) {
            throw new IllegalStateException(
                    "模型回傳的內容不是有效 JSON",
                    e
            );
        }
    }

    private void validate(LlmCopyContent content) {
        if (content == null) {
            throw new IllegalStateException("模型回傳內容無法解析");
        }

        if (content.title() == null || content.title().isBlank()) {
            throw new IllegalStateException("模型回傳內容缺少標題");
        }

        if (content.description() == null
                || content.description().isBlank()) {
            throw new IllegalStateException("模型回傳內容缺少商品描述");
        }

        List<String> bullets = content.bullets();

        if (bullets == null || bullets.size() != 3) {
            throw new IllegalStateException(
                    "模型回傳的賣點必須剛好三點"
            );
        }

        boolean hasBlankBullet = bullets.stream()
                .anyMatch(bullet -> bullet == null || bullet.isBlank());

        if (hasBlankBullet) {
            throw new IllegalStateException(
                    "模型回傳的賣點不可為空"
            );
        }
    }

    private String removeMarkdownCodeFence(String content) {
        String result = content.trim();

        // 若模型回傳 ```json 開頭，移除第一行。
        if (result.startsWith("```")) {
            int firstLineEnd = result.indexOf('\n');

            if (firstLineEnd >= 0) {
                result = result.substring(firstLineEnd + 1).trim();
            }
        }

        // 若模型回傳 ``` 結尾，也一併移除。
        if (result.endsWith("```")) {
            result = result.substring(0, result.length() - 3).trim();
        }

        return result;
    }
}