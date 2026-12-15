package com.example.ABC.copycompliance.documentimport;

import java.util.List;

/** Parsed fields returned to the browser; uploaded files are not persisted. */
public record DocumentImportResponse(
        String fileName,
        String title,
        List<String> bullets,
        String description,
        boolean visionOcrUsed,
        int visionOcrPages) {
}
