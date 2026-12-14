// 用來表示一次檢核結果中有包含多少的不同風險程度的內容
package com.example.ABC.dto;

public record CheckSummaryDto(
		Integer high,
		Integer medium,
		Integer hint
) {}
