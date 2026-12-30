package com.example.ABC.copycompliance.compliance;

/**
 * 檢核發現所在的文案欄位。
 * BULLET 時需搭配 bulletIndex（第幾點賣點，0 起算）。
 */
public enum ComplianceField {
    TITLE,
    BULLET,
    DESCRIPTION,
    /** 商品圖上的文字或畫面意象 */
    IMAGE
}
