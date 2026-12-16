package com.example.ABC.copycompliance.compliance;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

/** FR-04 檢核規則的資料存取（MySQL compliance_rules）。 */
public interface ComplianceRuleRepository extends JpaRepository<ComplianceRuleEntity, Long> {

    /** 只取啟用中的規則，依匯入順序（id）排列，與原本 CSV 的順序一致。 */
    List<ComplianceRuleEntity> findByEnabledTrueOrderByIdAsc();
}
