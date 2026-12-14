// 比照規格書檢核結果範例（POST /copies/{id}/check）建立的dto
package com.example.ABC.dto;

import java.util.List;

public record ComplianceCheckResponse(
		Long copyVersionId,
		CheckSummaryDto summary,
		Boolean submittable,
		List<ComplianceFindingDto> findings
) {}
