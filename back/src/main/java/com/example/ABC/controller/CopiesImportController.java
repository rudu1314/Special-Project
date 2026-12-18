package com.example.ABC.controller;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
public class CopiesImportController {

    private static final Pattern FIELD_PATTERN = Pattern.compile(
        "^(標題|賣點\\s*[1-3]|描述)\\s*[:：]\\s*(.*)$"
    );

    /** 接收前端欄位資料並回傳，供前端接續顯示檢核畫面。 */
    @PostMapping(
        path = "/api/copies-import/text",
        consumes = MediaType.APPLICATION_JSON_VALUE,
        produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<?> importText(@RequestBody CopyImportRequest request) {
        if (request == null) {
            return ResponseEntity.badRequest().body(new ErrorResponse("請提供文案資料"));
        }

        CopyImportData data = new CopyImportData(
            clean(request.title()),
            normalizeSellingPoints(request.sellingPoints()),
            clean(request.description())
        );

        String missing = findMissingFields(data);
        if (!missing.isEmpty()) {
            return ResponseEntity.badRequest()
                .body(new ErrorResponse("請填寫必要欄位：" + missing));
        }

        // 目前僅回傳欄位資料；此處尚未執行檢核或寫入資料庫。
        return ResponseEntity.ok(data);
    }

    /** 接收 TXT 檔，在後端解析標題、賣點與描述後回傳前端。 */
    @PostMapping(
        path = "/api/copies-import/file",
        consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
        produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<?> importFile(@RequestPart("file") MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) {
            return ResponseEntity.badRequest().body(new ErrorResponse("請選擇檔案"));
        }

        String filename = file.getOriginalFilename();
        if (filename == null || !filename.toLowerCase().endsWith(".txt")) {
            return ResponseEntity.badRequest()
                .body(new ErrorResponse("目前只支援 .txt 檔案"));
        }

        String content = new String(file.getBytes(), StandardCharsets.UTF_8);
        return ResponseEntity.ok(parseCopyText(content));
    }

    /** 接收原始 TXT 與修改後的欄位，回傳更新後 TXT 內容。 */
    @PostMapping(
        path = "/api/copies-import/edit",
        consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
        produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<?> editFile(
        @RequestPart("file") MultipartFile file,
        @RequestPart("data") CopyImportRequest request
    ) throws IOException {
        if (file == null || file.isEmpty()) {
            return ResponseEntity.badRequest().body(new ErrorResponse("請選擇要更新的 TXT 檔案"));
        }

        String filename = file.getOriginalFilename();
        if (filename == null || !filename.toLowerCase().endsWith(".txt")) {
            return ResponseEntity.badRequest()
                .body(new ErrorResponse("目前只支援 .txt 檔案"));
        }
        if (request == null) {
            return ResponseEntity.badRequest().body(new ErrorResponse("請提供修改後的文案欄位"));
        }

        CopyImportData data = new CopyImportData(
            singleLine(request.title()),
            normalizeSellingPoints(request.sellingPoints()).stream().map(this::singleLine).toList(),
            clean(request.description())
        );

        String missing = findMissingFields(data);
        if (!missing.isEmpty()) {
            return ResponseEntity.badRequest()
                .body(new ErrorResponse("請填寫必要欄位：" + missing));
        }

        String updatedContent = serializeCopyText(data);
        return ResponseEntity.ok(new CopyImportEditResponse(filename, updatedContent, data));
    }

    /** 接收多個 TXT，逐一解析欄位；目前不呼叫尚未提供的文案檢核 API。 */
    @PostMapping(
        path = "/api/copies-import/batch",
        consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
        produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<?> importBatch(@RequestParam("files") List<MultipartFile> files) throws IOException {
        if (files == null || files.isEmpty()) {
            return ResponseEntity.badRequest().body(new ErrorResponse("請選擇至少一個 TXT 檔案"));
        }

        List<CopyImportData> results = new ArrayList<>();
        for (MultipartFile file : files) {
            if (file == null || file.isEmpty()) {
                return ResponseEntity.badRequest().body(new ErrorResponse("批次清單含有空檔案"));
            }

            String filename = file.getOriginalFilename();
            if (filename == null || !filename.toLowerCase().endsWith(".txt")) {
                return ResponseEntity.badRequest()
                    .body(new ErrorResponse("批次匯入目前只支援 .txt 檔案"));
            }

            String content = new String(file.getBytes(), StandardCharsets.UTF_8);
            results.add(parseCopyText(content));
        }

        return ResponseEntity.ok(results);
    }
    private CopyImportData parseCopyText(String content) {
        String title = "";
        String description = "";
        String[] sellingPoints = {"", "", ""};
        List<String> descriptionLines = new ArrayList<>();
        boolean readingMultilineDescription = false;

        for (String rawLine : content.replace("\uFEFF", "").split("\\R")) {
            String line = rawLine.trim();

            if (line.matches("^描述開始\\s*[:：]?\\s*$")) {
                readingMultilineDescription = true;
                continue;
            }
            if (line.matches("^描述結束\\s*$")) {
                readingMultilineDescription = false;
                continue;
            }
            if (readingMultilineDescription) {
                descriptionLines.add(rawLine);
                continue;
            }

            Matcher matcher = FIELD_PATTERN.matcher(line);
            if (!matcher.matches()) {
                continue;
            }

            String key = matcher.group(1).replaceAll("\\s", "");
            String value = removeWrappingQuotes(matcher.group(2).trim());
            switch (key) {
                case "標題" -> title = value;
                case "賣點1" -> sellingPoints[0] = value;
                case "賣點2" -> sellingPoints[1] = value;
                case "賣點3" -> sellingPoints[2] = value;
                case "描述" -> description = value;
                default -> { }
            }
        }

        if (description.isBlank() && !descriptionLines.isEmpty()) {
            description = String.join("\n", descriptionLines).trim();
        }

        return new CopyImportData(title, List.of(sellingPoints), description);
    }

    private String serializeCopyText(CopyImportData data) {
        return "標題：" + data.title() + "\n"
            + "賣點1：" + data.sellingPoints().get(0) + "\n"
            + "賣點2：" + data.sellingPoints().get(1) + "\n"
            + "賣點3：" + data.sellingPoints().get(2) + "\n"
            + "描述開始：\n"
            + clean(data.description()) + "\n"
            + "描述結束\n";
    }

    private List<String> normalizeSellingPoints(List<String> points) {
        List<String> result = new ArrayList<>(List.of("", "", ""));
        if (points != null) {
            for (int i = 0; i < Math.min(points.size(), 3); i++) {
                result.set(i, clean(points.get(i)));
            }
        }
        return result;
    }

    private String findMissingFields(CopyImportData data) {
        List<String> missing = new ArrayList<>();
        if (data.title().isBlank()) missing.add("標題");
        for (int i = 0; i < data.sellingPoints().size(); i++) {
            if (data.sellingPoints().get(i).isBlank()) missing.add("賣點 " + (i + 1));
        }
        if (data.description().isBlank()) missing.add("描述");
        return String.join("、", missing);
    }

    private String clean(String value) {
        return value == null ? "" : value.trim();
    }

    private String singleLine(String value) {
        return clean(value).replaceAll("[\\r\\n]+", " ");
    }

    private String removeWrappingQuotes(String value) {
        if (value.length() < 2) return value;

        char first = value.charAt(0);
        char last = value.charAt(value.length() - 1);
        boolean wrapped = (first == '"' && last == '"')
            || (first == '\'' && last == '\'')
            || (first == '「' && last == '」')
            || (first == '『' && last == '』');
        return wrapped ? value.substring(1, value.length() - 1).trim() : value;
    }

    public record CopyImportRequest(String title, List<String> sellingPoints, String description) { }

    public record CopyImportData(String title, List<String> sellingPoints, String description) { }

    public record CopyImportEditResponse(String fileName, String content, CopyImportData data) { }

    public record ErrorResponse(String message) { }
}