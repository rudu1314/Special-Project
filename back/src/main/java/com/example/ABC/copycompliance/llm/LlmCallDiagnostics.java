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

    record Failure(String kind, Integer httpStatus, String causeType, String message) {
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
            String message = status == 404
                    ? "AI 服務回傳 HTTP 404：找不到模型「" + displayModel(model) + "」，請確認 LLM_MODEL／LLM_VISION_MODEL "
                            + "是該服務帳號實際可用的模型名稱"
                    : status == 401 || status == 403
                            ? "AI 服務回傳 HTTP " + status + "：金鑰無效或無權限，請確認 LLM_API_KEY"
                            : "AI 服務回傳 HTTP " + status;
            return new Failure("HTTP_ERROR", status, causeType, message);
        }

        Throwable current = error;
        for (int depth = 0; current != null && depth < 16; depth++, current = current.getCause()) {
            if (current instanceof HttpConnectTimeoutException) {
                return new Failure("CONNECT_TIMEOUT", null, causeType, "AI 連線逾時");
            }
            if (current instanceof SocketTimeoutException || current instanceof HttpTimeoutException
                    || current instanceof ConnectException && isTimeout(current.getMessage())) {
                String message = current.getMessage() == null ? "" : current.getMessage().toLowerCase(Locale.ROOT);
                if (message.contains("connect")) {
                    return new Failure("CONNECT_TIMEOUT", null, causeType, "AI 連線逾時");
                }
                if (message.contains("read")) {
                    return new Failure("READ_TIMEOUT", null, causeType, "AI 回應逾時");
                }
                return new Failure("TIMEOUT", null, causeType, "AI 呼叫逾時");
            }
        }

        current = error;
        for (int depth = 0; current != null && depth < 16; depth++, current = current.getCause()) {
            if (current instanceof UnknownHostException) {
                return new Failure("HOST_NOT_FOUND", null, causeType, "無法解析 AI 服務位址");
            }
        }
        if (error instanceof ResourceAccessException) {
            return new Failure("CONNECTION_ERROR", null, causeType, "AI 連線失敗");
        }
        return new Failure("CLIENT_ERROR", null, causeType, "AI 服務呼叫失敗");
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
