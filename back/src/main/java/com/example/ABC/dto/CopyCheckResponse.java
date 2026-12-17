
package com.example.ABC.dto;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class CopyCheckResponse {

    private Long copyId;

    private Integer versionNo;

    private String status;

    private long highRiskCount;

    private long mediumRiskCount;

    private long lowRiskCount;

    private List<FindingResponse> findings;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FindingResponse {

        private String field;

        private Integer bulletIndex;

        private String matchedText;

        private int start;

        private int end;

        private String riskLevel;

        private String legalBasis;

        private String reason;

        private String suggestion;
    }
}
