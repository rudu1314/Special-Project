package com.example.ABC.copycompliance.law;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

/** 法條資料存取（MySQL law_articles）。 */
public interface LawArticleRepository extends JpaRepository<LawArticleEntity, Long> {

    /** 依原文順序取整部法規（章名 + 條文）。 */
    List<LawArticleEntity> findByLawIdOrderBySortOrderAsc(Long lawId);

    /** 查單一條文，例如 articleNo = "第 28 條"。 */
    Optional<LawArticleEntity> findByLawIdAndArticleNo(Long lawId, String articleNo);

    long countByLawId(Long lawId);
}
