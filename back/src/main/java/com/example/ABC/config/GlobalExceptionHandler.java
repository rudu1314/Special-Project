package com.example.ABC.config;

import java.util.Map;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

import com.example.ABC.exception.BizException;
import com.example.ABC.vo.RspCode;

/** 統一錯誤回應：只回中文訊息，不把 Java 例外原文外洩到畫面。 */
@RestControllerAdvice
public class GlobalExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> handleResponseStatus(ResponseStatusException ex) {
        String message = ex.getReason() != null && !ex.getReason().isBlank()
                ? ex.getReason() : "操作失敗，請稍後再試。";
        return ResponseEntity.status(ex.getStatusCode()).body(Map.of("message", message));
    }
    
    /** BizException 例外處理*/
    @ExceptionHandler(BizException.class)
    public ResponseEntity<Map<String, String>> handleBizException(BizException ex) {
    	RspCode rspCode = ex.getRspCode();
    	HttpStatus status = HttpStatus.resolve(rspCode.getCode());
    	
    	// 預期外錯誤統一當 500 處理
    	if(status == null) status = HttpStatus.INTERNAL_SERVER_ERROR;
    	
    	return ResponseEntity.status(status).body(Map.of(
//    			"code", String.valueOf(rspCode),
    			"message:", ex.getMessage()
    			));
    	
    }
    
    // API參數錯誤例外處理
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, String>> handleValidationException(
            MethodArgumentNotValidException ex) {

        String message = ex.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + "：" + error.getDefaultMessage())
                .distinct()
                .collect(Collectors.joining("；"));

        if (message.isBlank()) {
            message = "請檢查輸入資料格式。";
        }
        
        return ResponseEntity.badRequest().body(Map.of(
                "message", message
        ));
    }
    
    // Body 內資料型別錯誤例外處理
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, String>> handleUnreadableMessage(
            HttpMessageNotReadableException ex) {
        return ResponseEntity.badRequest().body(Map.of(
                "message", "請求內容格式錯誤，請確認欄位型別與 JSON 格式。"
        ));
    }
    
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, String>> handleUnexpected(Exception ex) {
        log.error("未處理例外", ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Map.of("message", "伺服器發生錯誤，請稍後再試；若持續發生，請把操作時間告訴管理者查後端紀錄。"));
    }
}
