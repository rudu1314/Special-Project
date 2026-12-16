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
}
