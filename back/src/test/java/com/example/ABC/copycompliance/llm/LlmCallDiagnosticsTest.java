package com.example.ABC.copycompliance.llm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.net.http.HttpConnectTimeoutException;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import com.example.ABC.copycompliance.common.exception.LlmBadResponseException;

class LlmCallDiagnosticsTest {

    @Test
    void distinguishesReadAndConnectTimeouts() {
        var read = LlmCallDiagnostics.classify(
                new ResourceAccessException("request failed", new SocketTimeoutException("Read timed out")));
        var connect = LlmCallDiagnostics.classify(
                new ResourceAccessException("request failed", new HttpConnectTimeoutException("connect timed out")));
        var unknown = LlmCallDiagnostics.classify(
                new ResourceAccessException("request failed", new SocketTimeoutException("timed out")));

        assertEquals("READ_TIMEOUT", read.kind());
        assertEquals("CONNECT_TIMEOUT", connect.kind());
        assertEquals("TIMEOUT", unknown.kind());
        assertNull(read.httpStatus());
    }

    @Test
    void distinguishesConnectionAndHostFailures() {
        var refused = LlmCallDiagnostics.classify(
                new ResourceAccessException("request failed", new ConnectException("Connection refused")));
        var host = LlmCallDiagnostics.classify(
                new ResourceAccessException("request failed", new UnknownHostException("example.invalid")));
        var connectTimeout = LlmCallDiagnostics.classify(
                new ResourceAccessException("request failed", new ConnectException("Connection timed out")));

        assertEquals("CONNECTION_ERROR", refused.kind());
        assertEquals("HOST_NOT_FOUND", host.kind());
        assertEquals("CONNECT_TIMEOUT", connectTimeout.kind());
    }

    @Test
    void preservesHttpStatusWithoutReturningResponseText() {
        var failure = LlmCallDiagnostics.classify(new HttpClientErrorException(HttpStatus.BAD_REQUEST, "example"));
        assertEquals("BAD_REQUEST", failure.kind());
        assertEquals(400, failure.httpStatus());
        assertEquals("AI 服務拒絕請求，請檢查模型參數或請求格式", failure.message());
    }

    @Test
    void handlesOtherClientErrors() {
        var failure = LlmCallDiagnostics.classify(new RestClientException("example"));
        assertEquals("CLIENT_ERROR", failure.kind());
        assertEquals("AI 服務呼叫失敗", failure.message());
    }

    @Test
    void clientReturnsReadableTimeoutMessageWithoutNetworkCall() {
        RestClient restClient = RestClient.builder()
                .baseUrl("http://example.invalid")
                .requestFactory((uri, method) -> {
                    throw new SocketTimeoutException("Read timed out");
                })
                .build();
        var properties = new LlmProperties("http://example.invalid", "test", "test", 30, "");
        var client = new OpenAiCompatibleLlmClient(restClient, properties);

        var error = assertThrows(LlmBadResponseException.class,
                () -> client.chat("system", "test", LlmOptions.forCheck()));
        assertEquals("AI 回應逾時", error.getMessage());
    }
}
