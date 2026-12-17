
package com.example.ABC.controller;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.example.ABC.service.ExportService;

@RestController
@RequestMapping("/api/copies")
@CrossOrigin(origins = "http://localhost:4200")
public class ExportController {

    private final ExportService exportService;

    public ExportController(ExportService exportService) {
        this.exportService = exportService;
    }

    // 匯出 TXT
    @GetMapping("/{id}/export/txt")
    public ResponseEntity<byte[]> exportTxt(
            @PathVariable("id") Long id) {

        byte[] file = exportService.exportTxt(id);

        return ResponseEntity.ok()
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"copy-" + id + ".txt\"")
                .contentType(
                        new MediaType("text", "plain",
                                java.nio.charset.StandardCharsets.UTF_8))
                .body(file);
    }

    // 匯出 CSV
    @GetMapping("/{id}/export/csv")
    public ResponseEntity<byte[]> exportCsv(
            @PathVariable("id") Long id) {

        byte[] file = exportService.exportCsv(id);

        return ResponseEntity.ok()
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"copy-" + id + ".csv\"")
                .contentType(
                        new MediaType("text", "csv",
                                java.nio.charset.StandardCharsets.UTF_8))
                .body(file);
    }
}
