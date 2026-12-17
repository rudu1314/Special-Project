package com.example.ABC.copycompliance.llm;

/**
 * 單次呼叫的參數。生成文案 temperature 用 0.2 以下，檢核用 0（越低越穩定、越不會亂發揮）。
 */
public record LlmOptions(double temperature) {

    public static LlmOptions forGeneration() {
        return new LlmOptions(0.2);
    }

    public static LlmOptions forCheck() {
        return new LlmOptions(0);
    }
}
