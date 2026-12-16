
package com.example.ABC.service;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.ABC.entity.Copy;
import com.example.ABC.entity.CopyVersion;
import com.example.ABC.entity.Product;
import com.example.ABC.repository.CopyRepository;
import com.example.ABC.repository.CopyVersionRepository;

@Service
@Transactional(readOnly = true)
public class ExportService {

    private final CopyRepository copyRepository;
    private final CopyVersionRepository copyVersionRepository;

    public ExportService(
            CopyRepository copyRepository,
            CopyVersionRepository copyVersionRepository) {

        this.copyRepository = copyRepository;
        this.copyVersionRepository = copyVersionRepository;
    }

    // 查詢已核准的商品文案
    private Copy getApprovedCopy(Long id) {

        Copy copy = copyRepository.findById(id)
                .orElseThrow(() ->
                        new RuntimeException("找不到商品文案"));

        if (!"APPROVED".equals(copy.getStatus())) {
            throw new IllegalStateException(
                    "只有已核准的文案才能匯出");
        }

        return copy;
    }

    // 查詢目前文案版本
    private CopyVersion getCurrentVersion(Copy copy) {

        return copyVersionRepository
                .findByCopyIdAndVersionNo(
                        copy.getId(),
                        copy.getCurrentVersion())
                .orElseThrow(() ->
                        new RuntimeException("找不到目前的文案版本"));
    }

    // 取得商品名稱
    private String getProductName(Copy copy) {

        Product product = copy.getProduct();

        if (product == null) {
            return "";
        }

        return value(product.getName());
    }

    // 匯出 TXT
    public byte[] exportTxt(Long id) {

        Copy copy = getApprovedCopy(id);
        CopyVersion version = getCurrentVersion(copy);

        StringBuilder content = new StringBuilder();

        content.append("商品名稱：")
                .append(getProductName(copy))
                .append("\n\n");

        content.append("文案標題：")
                .append(value(version.getTitle()))
                .append("\n\n");

        content.append("三點賣點：\n");

        List<String> bullets = version.getBullets();

        for (int i = 0; i < 3; i++) {

            String bullet = "";

            if (bullets != null && i < bullets.size()) {
                bullet = value(bullets.get(i));
            }

            content.append(i + 1)
                    .append(". ")
                    .append(bullet)
                    .append("\n");
        }

        content.append("\n商品描述：\n")
                .append(value(version.getDescription()))
                .append("\n\n");

        content.append("免責聲明：\n")
                .append("");

        return content.toString()
                .getBytes(StandardCharsets.UTF_8);
    }

    // 匯出 CSV
    public byte[] exportCsv(Long id) {

        Copy copy = getApprovedCopy(id);
        CopyVersion version = getCurrentVersion(copy);

        StringBuilder csv = new StringBuilder();

        // UTF-8 BOM，方便 Excel 正確辨識中文
        csv.append('\uFEFF');

        csv.append("欄位,內容\n");

        appendCsvRow(csv, "商品名稱", getProductName(copy));

        appendCsvRow(csv, "文案標題", version.getTitle());

        List<String> bullets = version.getBullets();

        for (int i = 0; i < 3; i++) {

            String bullet = "";

            if (bullets != null && i < bullets.size()) {
                bullet = bullets.get(i);
            }

            appendCsvRow(csv, "賣點" + (i + 1), bullet);
        }

        appendCsvRow(
                csv,
                "商品描述",
                version.getDescription());

        // 新版 CopyVersion 尚未提供 disclaimer 欄位
        appendCsvRow(csv, "免責聲明", "");

        return csv.toString()
                .getBytes(StandardCharsets.UTF_8);
    }

    // CSV 欄位處理，避免逗號及雙引號造成格式錯誤
    private void appendCsvRow(
            StringBuilder csv,
            String field,
            String value) {

        csv.append(escapeCsv(field))
                .append(",")
                .append(escapeCsv(value))
                .append("\n");
    }

    private String escapeCsv(String value) {

        if (value == null) {
            value = "";
        }

        return "\""
                + value.replace("\"", "\"\"")
                + "\"";
    }

    private String value(String value) {
        return value == null ? "" : value;
    }
}
