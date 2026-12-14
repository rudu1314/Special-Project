package com.example.ABC.copywriting.Service;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class OpenRouterClient {

    private final RestClient restClient;
    private final String apiKey;
    private final String model;

    public OpenRouterClient(
            @Value("${openrouter.base-url}") String baseUrl,
            @Value("${openrouter.api-key:}") String apiKey,
            @Value("${openrouter.model:openrouter/free}") String model) {

        this.apiKey = apiKey;
        this.model = model;

        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .build();
    }

    public GenerationResult generate(String prompt) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException("尚未設定 OpenRouter API Key");
        }

        var request = new ChatCompletionRequest(
                model,
                List.of(new ChatMessage("user", prompt)),
                0.2
        );

        var response = restClient.post()
                .uri("/chat/completions")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                .body(request)
                .retrieve()
                .body(ChatCompletionResponse.class);

        if (response == null || response.choices() == null || response.choices().isEmpty()) {
            throw new IllegalStateException("OpenRouter 沒有回傳文案內容");
        }

        var message = response.choices().get(0).message();

        if (message == null || message.content() == null || message.content().isBlank()) {
            throw new IllegalStateException("OpenRouter 回傳的文案是空的");
        }

        String actualModel = response.model() == null
                ? model
                : response.model();

        return new GenerationResult(message.content(), actualModel);
    }

    private record ChatCompletionRequest(
            String model,
            List<ChatMessage> messages,
            double temperature) {
    }

    private record ChatMessage(String role, String content) {
    }

    private record ChatCompletionResponse(
            String model,
            List<Choice> choices) {
    }

    private record Choice(ChatMessage message) {
    }

    public record GenerationResult(String content, String model) {
    }
}