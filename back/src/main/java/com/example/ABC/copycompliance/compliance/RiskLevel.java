package com.example.ABC.copycompliance.compliance;

/**
 * 檢核發現的風險等級。
 * ALLOW（白名單）不產生 finding，所以不在這裡。
 */
public enum RiskLevel {
    /** 明確違規，例如醫療效能宣稱；存在 HIGH 時不可送審 */
    HIGH,
    /** 誇大或易誤導 */
    MEDIUM,
    /** 建議人工確認 */
    HINT
}
