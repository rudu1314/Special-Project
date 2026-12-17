package com.example.ABC.copycompliance.llm;

import java.time.Duration;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * 建立呼叫 LLM 專用的 RestClient：設定 base URL 與逾時。
 * 把設定放在這裡、而不是寫在 OpenAiCompatibleLlmClient 裡，測試時才能換成假的伺服器。
 */
@Configuration
@EnableConfigurationProperties(LlmProperties.class)
public class LlmConfig {

    @Bean
    public RestClient llmRestClient(RestClient.Builder builder, LlmProperties properties) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(10));
        factory.setReadTimeout(Duration.ofSeconds(properties.timeoutSeconds()));
        return builder
                .baseUrl(properties.baseUrl() == null ? "" : properties.baseUrl())
                .requestFactory(factory)
                .build();
    }
}
