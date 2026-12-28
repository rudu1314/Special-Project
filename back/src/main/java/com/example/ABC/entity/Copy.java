package com.example.ABC.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;

@Entity
@Table(name = "copies")
@Data
@NoArgsConstructor
public class Copy {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    // GENERATED / IMPORTED
    @Column(nullable = false, length = 20)
    private String source;

    // DRAFT / CHECKED / SUBMITTED / APPROVED / REJECTED
    @Column(nullable = false, length = 20)
    private String status = "DRAFT";

    @Column(name = "current_version", nullable = false)
    private Integer currentVersion = 1;
 // 文案建立時間
    @Column(name = "created_at")
    private LocalDateTime createdAt;

    // 文案最後修改時間
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    // 新增文案時自動記錄時間
    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    // 修改文案時自動更新時間
    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
 // 送審人
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "submitted_by")
    private User submittedBy;

    // 送審時間
    @Column(name = "submitted_at")
    private LocalDateTime submittedAt;
}
