package com.example.ABC.copycompliance.documentimport;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.example.ABC.copycompliance.common.exception.LlmBadResponseException;
import com.example.ABC.copycompliance.common.exception.LlmRateLimitedException;

/** Upload endpoint for importing existing product-copy documents. */
@RestController
@RequestMapping("/api/v1/compliance")
public class DocumentImportController {

    private final DocumentImportService documentImportService;

    public DocumentImportController(DocumentImportService documentImportService) {
        this.documentImportService = documentImportService;
    }

    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public DocumentImportResponse importDocument(@RequestPart("file") MultipartFile file) {
        return documentImportService.importFile(file);
    }

    @ExceptionHandler(LlmRateLimitedException.class)
    public ResponseEntity<Map<String, String>> handleRateLimited(LlmRateLimitedException ex) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(Map.of("message", ex.getMessage()));
    }

    @ExceptionHandler(LlmBadResponseException.class)
    public ResponseEntity<Map<String, String>> handleBadLlmResponse(LlmBadResponseException ex) {
        return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                .body(Map.of("message", ex.getMessage()));
    }
}
