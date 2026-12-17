package com.example.ABC.copycompliance.compliance;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.ABC.entity.ComplianceRule;

/**
 * FR-04 檢核規則的資料存取（MySQL compliance_rules）。
 * Entity 統一使用 com.example.ABC.entity.ComplianceRule（category_id 外鍵版），
 * 不要再新增第二套對應同一張表的 Entity。
 */
public interface ComplianceRuleRepository extends JpaRepository<ComplianceRule, Long> {

    /** 只取啟用中的規則，依匯入順序（id）排列，與原本 CSV 的順序一致。 */
    List<ComplianceRule> findByEnabledTrueOrderByIdAsc();

    /** 依所選品類載入啟用規則，避免其他品類的詞句誤觸。 */
    List<ComplianceRule> findByCategory_IdAndEnabledTrueOrderByIdAsc(Long categoryId);

    long countByCategory_IdAndEnabledTrue(Long categoryId);
}
