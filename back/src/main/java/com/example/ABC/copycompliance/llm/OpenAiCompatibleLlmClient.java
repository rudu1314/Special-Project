package com.example.ABC.copycompliance.llm;

import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import com.example.ABC.copycompliance.common.exception.LlmBadResponseException;
import com.example.ABC.copycompliance.common.exception.LlmRateLimitedException;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * 呼叫 OpenAI 相容的 /chat/completions。免費 LLM 服務大多支援這個格式，
 * 換服務只要改環境變數，不用改程式。
 */
@Component
public class OpenAiCompatibleLlmClient implements LlmClient {

    private static final Logger log = LoggerFactory.getLogger(OpenAiCompatibleLlmClient.class);

    private final RestClient restClient;
    private final LlmProperties properties;

    /** llmRestClient 由 LlmConfig 建立（已設定 base URL 與逾時） */
    public OpenAiCompatibleLlmClient(RestClient llmRestClient, LlmProperties properties) {
        this.restClient = llmRestClient;
        this.properties = properties;
    }

    @Override
    public String chat(String systemPrompt, String userPrompt, LlmOptions options) {
        return send(properties.model(), systemPrompt, userPrompt, options);
    }

    /**
     * user 訊息的 content 改成陣列：一段文字＋一張圖片（data URL）。
     * 這是 OpenAI 相容 API 傳圖片的格式，Groq 等服務都支援。
     */
    @Override
    public String chatWithImage(String systemPrompt, String userPrompt, LlmImage image, LlmOptions options) {
        if (properties.visionModel() == null || properties.visionModel().isBlank()) {
            throw new LlmBadResponseException("尚未設定 LLM_VISION_MODEL，無法檢核圖片");
        }
        List<Map<String, Object>> content = List.of(
                Map.of("type", "text", "text", userPrompt),
                Map.of("type", "image_url", "image_url", Map.of("url", image.toDataUrl())));
        return send(properties.visionModel(), systemPrompt, content, options);
    }

    /** userContent 是文字（String）或「文字＋圖片」的陣列 */
    private String send(String model, String systemPrompt, Object userContent, LlmOptions options) {
        if (properties.baseUrl() == null || properties.baseUrl().isBlank()) {
            throw new LlmBadResponseException("尚未設定 LLM_BASE_URL，無法呼叫 AI 服務");
        }
        Map<String, Object> body = Map.of(
                "model", model,
                "temperature", options.temperature(),
                "messages", List.of(
                        Map.of("role", "system", "content", systemPrompt),
                        Map.of("role", "user", "content", userContent)));
        long startedAt = System.nanoTime();
        try {
            ChatResponse response = restClient.post()
                    .uri("/chat/completions")
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("Authorization", "Bearer " + properties.apiKey())
                    .body(body)
                    .retrieve()
                    // 429 速率限制、402 額度不足（例如帳號未開通付費或免費方案）→ 503 LLM_RATE_LIMITED
                    .onStatus(status -> status.value() == HttpStatus.TOO_MANY_REQUESTS.value()
                            || status.value() == HttpStatus.PAYMENT_REQUIRED.value(), (req, res) -> {
                        var headers = res.getHeaders();
                        String retryAfter = headers.getFirst("Retry-After");
                        String failureKind = res.getStatusCode().value() == HttpStatus.TOO_MANY_REQUESTS.value()
                                ? "RATE_LIMITED" : "QUOTA_OR_BILLING_LIMIT";
                        log.warn("LLM 供應商錯誤，原因={}，耗時={}ms，HTTP 狀態={}，Retry-After={}，剩餘請求={}，剩餘 tokens={}，重置請求={}，重置 tokens={}，追蹤={}",
                                failureKind, elapsedMillis(startedAt), res.getStatusCode().value(), retryAfter,
                                headers.getFirst("x-ratelimit-remaining-requests"),
                                headers.getFirst("x-ratelimit-remaining-tokens"),
                                headers.getFirst("x-ratelimit-reset-requests"),
                                headers.getFirst("x-ratelimit-reset-tokens"), MDC.get("classificationId"));
                        throw new LlmRateLimitedException("AI 服務達到速率或額度限制"
                                + (retryAfter == null ? "，請稍後再試" : "，請於 " + retryAfter + " 秒後重試"));
                    })
                    .body(ChatResponse.class);
            if (response == null || response.choices() == null || response.choices().isEmpty()
                    || response.choices().get(0).message() == null) {
                throw new LlmBadResponseException("AI 服務沒有回傳內容");
            }
            Usage usage = response.usage();
            if (usage == null) {
                log.info("LLM 呼叫完成，耗時={}ms，tokens=unavailable，分類追蹤={}",
                        elapsedMillis(startedAt), MDC.get("classificationId"));
            } else {
                log.info("LLM 呼叫完成，耗時={}ms，輸入 tokens={}，輸出 tokens={}，總 tokens={}，分類追蹤={}",
                        elapsedMillis(startedAt), usage.promptTokens(), usage.completionTokens(),
                        usage.totalTokens(), MDC.get("classificationId"));
            }
            return response.choices().get(0).message().content();
        } catch (RestClientException ex) {
            LlmCallDiagnostics.Failure failure = LlmCallDiagnostics.classify(ex);
            log.warn("LLM 服務呼叫失敗，原因={}，耗時={}ms，HTTP 狀態={}，例外類型={}，Retry-After={}，剩餘請求={}，剩餘 tokens={}，重置請求={}，重置 tokens={}，追蹤={}",
                    failure.kind(), elapsedMillis(startedAt), failure.httpStatus(), failure.causeType(),
                    failure.retryAfter(), failure.remainingRequests(), failure.remainingTokens(),
                    failure.resetRequests(), failure.resetTokens(),
                    MDC.get("classificationId"));
            throw new LlmBadResponseException(failure.message());
        }
    }

    private static long elapsedMillis(long startedAt) {
        return (System.nanoTime() - startedAt) / 1_000_000;
    }

    @Override
    public String modelName() {
        return properties.model();
    }

    /** /chat/completions 回應中我們需要的部分；其他欄位忽略 */
    @JsonIgnoreProperties(ignoreUnknown = true)
    record ChatResponse(List<Choice> choices, Usage usage) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Usage(@JsonProperty("prompt_tokens") Integer promptTokens,
                 @JsonProperty("completion_tokens") Integer completionTokens,
                 @JsonProperty("total_tokens") Integer totalTokens) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Choice(Message message) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Message(String content) {
    }
}
