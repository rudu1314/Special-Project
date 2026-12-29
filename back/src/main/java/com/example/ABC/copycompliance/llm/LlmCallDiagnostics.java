package com.example.ABC.copycompliance.llm;

import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpTimeoutException;
import java.util.Locale;

import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/** 將例外分類為可顯示的訊息，不使用例外原文或回應內容。 */
final class LlmCallDiagnostics {

    record Failure(String kind, Integer httpStatus, String causeType, String message,
                   String retryAfter, String remainingRequests, String remainingTokens,
                   String resetRequests, String resetTokens) {
    }

    private LlmCallDiagnostics() {
    }

    static Failure classify(RestClientException error) {
        return classify(error, null);
    }

    static Failure classify(RestClientException error, String model) {
        Throwable root = deepestCause(error);
        String causeType = root.getClass().getSimpleName();
        if (error instanceof RestClientResponseException response) {
            int status = response.getStatusCode().value();
            String kind = switch (status) {
                case 400 -> "BAD_REQUEST";
                case 401 -> "AUTHENTICATION_ERROR";
                case 403 -> "PERMISSION_ERROR";
                case 404 -> "MODEL_OR_ENDPOINT_NOT_FOUND";
                case 413 -> "REQUEST_TOO_LARGE";
                case 422 -> "INVALID_MODEL_REQUEST";
                case 429 -> "RATE_LIMITED";
                case 402 -> "QUOTA_OR_BILLING_LIMIT";
                default -> status >= 500 ? "PROVIDER_SERVER_ERROR" : "HTTP_ERROR";
            };
            String message = switch (status) {
                case 400 -> "AI 服務拒絕請求，請檢查模型參數或請求格式";
                case 401 -> "AI 服務驗證失敗，請檢查 API key";
                case 403 -> "AI 服務拒絕存取，請檢查模型權限";
                case 404 -> "AI 模型或 API 位址不存在，請檢查設定";
                case 413 -> "送給 AI 的內容過大，請縮短文案或法規上下文";
                case 422 -> "AI 服務無法處理此請求，請檢查模型與輸入內容";
                case 429 -> "AI 服務達到速率限制，請依重試時間稍後再試";
                case 402 -> "AI 服務額度或帳務限制，請查看 Groq Console";
                default -> status >= 500 ? "AI 服務暫時發生錯誤，請稍後再試" : "AI 服務回傳 HTTP " + status;
            };
            var headers = response.getResponseHeaders();
            return new Failure(kind, status, causeType, message,
                    header(headers, "Retry-After"), header(headers, "x-ratelimit-remaining-requests"),
                    header(headers, "x-ratelimit-remaining-tokens"), header(headers, "x-ratelimit-reset-requests"),
                    header(headers, "x-ratelimit-reset-tokens"));
        }

        Throwable current = error;
        for (int depth = 0; current != null && depth < 16; depth++, current = current.getCause()) {
            if (current instanceof HttpConnectTimeoutException) {
                return simple("CONNECT_TIMEOUT", causeType, "AI 連線逾時");
            }
            if (current instanceof SocketTimeoutException || current instanceof HttpTimeoutException
                    || current instanceof ConnectException && isTimeout(current.getMessage())) {
                String message = current.getMessage() == null ? "" : current.getMessage().toLowerCase(Locale.ROOT);
                if (message.contains("connect")) {
                    return simple("CONNECT_TIMEOUT", causeType, "AI 連線逾時");
                }
                if (message.contains("read")) {
                    return simple("READ_TIMEOUT", causeType, "AI 回應逾時");
                }
                return simple("TIMEOUT", causeType, "AI 呼叫逾時");
            }
        }

        current = error;
        for (int depth = 0; current != null && depth < 16; depth++, current = current.getCause()) {
            if (current instanceof UnknownHostException) {
                return simple("HOST_NOT_FOUND", causeType, "無法解析 AI 服務位址");
            }
        }
        if (error instanceof ResourceAccessException) {
            return simple("CONNECTION_ERROR", causeType, "AI 連線失敗");
        }
        return simple("CLIENT_ERROR", causeType, "AI 服務呼叫失敗");
    }

    private static Failure simple(String kind, String causeType, String message) {
        return new Failure(kind, null, causeType, message, null, null, null, null, null);
    }

    private static String header(org.springframework.http.HttpHeaders headers, String name) {
        return headers == null ? null : headers.getFirst(name);
    }

    /** 模型欄位若誤填金鑰（gsk_／sk- 開頭）絕不回顯，避免金鑰出現在畫面與截圖。 */
    private static String displayModel(String model) {
        if (model == null) {
            return "";
        }
        String trimmed = model.trim();
        if (trimmed.startsWith("gsk_") || trimmed.startsWith("sk-") || trimmed.length() > 80) {
            return "（看起來像金鑰而非模型名稱，已隱藏）";
        }
        return trimmed;
    }

    private static boolean isTimeout(String message) {
        if (message == null) return false;
        String lower = message.toLowerCase(Locale.ROOT);
        return lower.contains("timed out") || lower.contains("timeout");
    }

    private static Throwable deepestCause(Throwable error) {
        Throwable current = error;
        for (int depth = 0; depth < 16 && current.getCause() != null && current.getCause() != current; depth++) {
            current = current.getCause();
        }
        return current;
    }
}
