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

    // 送審人姓名
    private String submittedByName;

    // 送審時間
    private LocalDateTime submittedAt;

    // 中風險數量
    private Long mediumRiskCount;

    public CopyListResponse(
            Long id,
            String productName,
            String title,
            String status,
            Integer currentVersion,
            LocalDateTime updatedAt,
            String submittedByName,
            LocalDateTime submittedAt,
            Long mediumRiskCount) {

        this.id = id;
        this.productName = productName;
        this.title = title;
        this.status = status;
        this.currentVersion = currentVersion;
        this.updatedAt = updatedAt;
        this.submittedByName = submittedByName;
        this.submittedAt = submittedAt;
        this.mediumRiskCount = mediumRiskCount;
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

    public String getSubmittedByName() {
        return submittedByName;
    }

    public LocalDateTime getSubmittedAt() {
        return submittedAt;
    }

    public Long getMediumRiskCount() {
        return mediumRiskCount;
    }
}