package com.example.ABC.copycompliance.compliance;

/**
 * 一筆已驗證的檢核發現。
 *
 * start / end 是該欄位文字內的 UTF-16 索引，end 為不含（exclusive），
 * 即 text.substring(start, end).equals(matchedText)。
 * 位置一律由後端計算，不採用模型回傳的索引。
 *
 * @param bulletIndex field 為 BULLET 時是第幾點（0 起算），否則為 null
 * @param legalBasis  檢核當下的條文快照，存 DB 後規則被編輯也不會跟著變
 */
public record ComplianceFinding(
        ComplianceField field,
        Integer bulletIndex,
        String matchedText,
        int start,
        int end,
        RiskLevel riskLevel,
        String legalBasis,
        String reason,
        String suggestion) {
}
