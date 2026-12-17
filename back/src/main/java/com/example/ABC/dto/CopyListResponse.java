
package com.example.ABC.dto;

public class CopyListResponse {

    private Long id;
    private String productName;
    private String title;
    private String status;
    private Integer currentVersion;

    public CopyListResponse(
            Long id,
            String productName,
            String title,
            String status,
            Integer currentVersion) {

        this.id = id;
        this.productName = productName;
        this.title = title;
        this.status = status;
        this.currentVersion = currentVersion;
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
}
