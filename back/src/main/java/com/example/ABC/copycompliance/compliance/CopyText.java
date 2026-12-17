package com.example.ABC.copycompliance.compliance;

import java.util.List;

/**
 * 待檢核的文案內容（對應 copy_versions 的 title / bullets / description）。
 */
public record CopyText(String title, List<String> bullets, String description) {
}
