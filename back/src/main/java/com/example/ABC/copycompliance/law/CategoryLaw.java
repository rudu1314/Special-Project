package com.example.ABC.copycompliance.law;

import com.example.ABC.entity.Category;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/** 品類可適用的法規。資料庫表 category_laws。 */
@Entity
@Table(name = "category_laws", uniqueConstraints = {
        @UniqueConstraint(name = "uk_category_laws_category_law", columnNames = { "category_id", "law_id" })
})
public class CategoryLaw {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "law_id", nullable = false)
    private LawEntity law;

    @Column(nullable = false)
    private Boolean enabled = true;

    public CategoryLaw() {
    }

    public CategoryLaw(Category category, LawEntity law) {
        this.category = category;
        this.law = law;
        this.enabled = true;
    }

    public Long getId() { return id; }
    public Category getCategory() { return category; }
    public LawEntity getLaw() { return law; }
    public Boolean getEnabled() { return enabled; }
}
