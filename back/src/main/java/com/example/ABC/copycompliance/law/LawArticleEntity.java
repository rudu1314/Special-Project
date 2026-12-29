package com.example.ABC.copycompliance.law;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * 法條（MySQL 資料表 law_articles）。
 * articleType：C = 章名、A = 條文。《食品安全衛生管理法》共 10 章、70 條。
 * FR-04 的母法依據是第 28 條（第五章 食品標示及廣告管理）。
 */
@Entity
@Table(name = "law_articles")
public class LawArticleEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "law_id", nullable = false)
    private Long lawId;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(name = "article_type", nullable = false, length = 10)
    private String articleType;

    @Column(name = "chapter_title", length = 200)
    private String chapterTitle;

    @Column(name = "article_no", length = 50)
    private String articleNo;

    @Column(name = "article_content", nullable = false, columnDefinition = "TEXT")
    private String articleContent;

    public LawArticleEntity() {
    }

    public LawArticleEntity(Long lawId, int sortOrder, String articleType, String chapterTitle,
                            String articleNo, String articleContent) {
        this.lawId = lawId;
        this.sortOrder = sortOrder;
        this.articleType = articleType;
        this.chapterTitle = chapterTitle;
        this.articleNo = articleNo;
        this.articleContent = articleContent;
    }

    public Long getId() {
        return id;
    }

    public Long getLawId() {
        return lawId;
    }

    public int getSortOrder() {
        return sortOrder;
    }

    public String getArticleType() {
        return articleType;
    }

    public String getChapterTitle() {
        return chapterTitle;
    }

    public String getArticleNo() {
        return articleNo;
    }

    public void setArticleNo(String articleNo) {
        this.articleNo = articleNo;
    }

    public void setArticleContent(String articleContent) {
        this.articleContent = articleContent;
    }

    public String getArticleContent() {
        return articleContent;
    }
}
