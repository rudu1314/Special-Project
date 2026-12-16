package com.example.ABC.copycompliance.law;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * 法規主檔（MySQL 資料表 laws）。
 * 目前匯入《食品安全衛生管理法》1 部，由
 * back/db/food-safety-law-mysql.sql 匯入。
 */
@Entity
@Table(name = "laws")
public class LawEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "law_level", nullable = false, length = 50)
    private String lawLevel;

    @Column(name = "law_name", nullable = false, unique = true, length = 200)
    private String lawName;

    @Column(name = "law_url", length = 500)
    private String lawUrl;

    @Column(name = "law_category", length = 200)
    private String lawCategory;

    @Column(name = "law_modified_date", length = 20)
    private String lawModifiedDate;

    @Column(name = "eng_law_name", length = 300)
    private String engLawName;

    public LawEntity() {
    }

    public LawEntity(String lawLevel, String lawName, String lawUrl, String lawCategory,
                     String lawModifiedDate, String engLawName) {
        this.lawLevel = lawLevel;
        this.lawName = lawName;
        this.lawUrl = lawUrl;
        this.lawCategory = lawCategory;
        this.lawModifiedDate = lawModifiedDate;
        this.engLawName = engLawName;
    }

    public Long getId() {
        return id;
    }

    public String getLawLevel() {
        return lawLevel;
    }

    public String getLawName() {
        return lawName;
    }

    public String getLawUrl() {
        return lawUrl;
    }

    public String getLawCategory() {
        return lawCategory;
    }

    public String getLawModifiedDate() {
        return lawModifiedDate;
    }

    public String getEngLawName() {
        return engLawName;
    }
}
