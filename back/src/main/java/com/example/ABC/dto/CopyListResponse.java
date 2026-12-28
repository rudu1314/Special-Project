
package com.example.ABC.dto;

import java.time.LocalDateTime;

public class CopyListResponse {

    private Long id;

    private String productName;

    private String title;

    private String status;

    private Integer currentVersion;

    // 文案最後修改時間
    private LocalDateTime updatedAt;

    public CopyListResponse(
            Long id,
            String productName,
            String title,
            String status,
            Integer currentVersion,
            LocalDateTime updatedAt) {

        this.id = id;
        this.productName = productName;
        this.title = title;
        this.status = status;
        this.currentVersion = currentVersion;
        this.updatedAt = updatedAt;
    }

    public Long getId() {
        return id;
    }

    public String getProductName() {
        return productName;
    }

    public String getTitle() {
        return title;
    }

    public String getStatus() {
        return status;
    }

    public Integer getCurrentVersion() {
        return currentVersion;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}
