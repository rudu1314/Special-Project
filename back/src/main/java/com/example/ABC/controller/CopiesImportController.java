package com.example.ABC.controller;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
public class CopiesImportController {

    /* 接收使用者貼上的文案，回傳內容供前端導向檢核頁面。*/
    @PostMapping(
        path = "/api/copies-import/text",
        consumes = MediaType.APPLICATION_JSON_VALUE,
        produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<Map<String, String>> importText(
            @org.springframework.web.bind.annotation.RequestBody ImportTextRequest request) {
        if (request.content() == null || request.content().isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("message", "請輸入文案"));
        }

        return ResponseEntity.ok(Map.of("content", request.content()));
    }

    /* 接收 .txt 或 .csv 檔案，回傳檔案內容供前端導向檢核頁面。*/
    @PostMapping(
        path = "/api/copies-import/file",
        consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
        produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<Map<String, String>> importFile(
            @RequestPart("file") MultipartFile file) throws IOException {
        if (file.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("message", "請選擇檔案"));
        }

        String filename = file.getOriginalFilename();
        if (filename == null ||
                !(filename.toLowerCase().endsWith(".txt")
                  || filename.toLowerCase().endsWith(".csv"))) {
            return ResponseEntity.badRequest()
                .body(Map.of("message", "僅支援 .txt 或 .csv 檔案"));
        }

        String content = new String(file.getBytes(), StandardCharsets.UTF_8);
        return ResponseEntity.ok(Map.of("content", content));
    }

    public record ImportTextRequest(String content) {}
}