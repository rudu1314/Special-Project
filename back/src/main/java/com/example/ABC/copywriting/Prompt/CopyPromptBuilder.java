package com.example.ABC.copywriting.Prompt;

import java.util.List;

import org.springframework.stereotype.Component;

import com.example.ABC.entity.CopyTemplate;
import com.example.ABC.entity.Product;

@Component
public class CopyPromptBuilder {

    public String build(Product product, CopyTemplate template) {
        String productPoints = joinOrDefault(
                product.getSellingPoints(),
                "尚未提供"
        );

        String examples = joinOrDefault(
                template.getFewShotExamples(),
                "尚未提供"
        );

        String categoryName = product.getCategory().getName();
        String legalSummary = valueOrDefault(
                product.getCategory().getLegalSummary(),
                "尚未提供"
        );
        String categoryBrandGuide = valueOrDefault(
                product.getCategory().getBrandGuide(),
                "尚未提供"
        );
        String templateBrandGuide = valueOrDefault(
                template.getBrandGuide(),
                "尚未提供"
        );

        return """
                你是商品文案撰寫助手。請只根據提供的商品資料撰寫，不要自行添加商品功效或未提供的資訊。

                商品類別：
                %s

                法規摘要：
                %s

                類別品牌規範：
                %s

                模板品牌規範：
                %s

                目標通路：
                %s

                通路模板：
                %s

                參考範例：
                %s

                商品資料：
                品名：%s
                規格：%s
                成分：%s
                產地：%s
                商品賣點：%s

                請只輸出 JSON，不要加 Markdown 程式碼區塊，格式如下：
                {
                  "title": "文案標題",
                  "bullets": ["賣點一", "賣點二", "賣點三"],
                  "description": "商品描述"
                }

                bullets 必須剛好有三點。只能使用上方提供的商品資料。
                """.formatted(
                categoryName,
                legalSummary,
                categoryBrandGuide,
                templateBrandGuide,
                template.getChannel(),
                template.getTemplateBody(),
                examples,
                product.getName(),
                valueOrDefault(product.getSpec(), "尚未提供"),
                valueOrDefault(product.getIngredients(), "尚未提供"),
                valueOrDefault(product.getOrigin(), "尚未提供"),
                productPoints
        );
    }

    private String joinOrDefault(List<String> values, String defaultValue) {
        if (values == null || values.isEmpty()) {
            return defaultValue;
        }
        return String.join("、", values);
    }

    private String valueOrDefault(String value, String defaultValue) {
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        return value;
    }
}