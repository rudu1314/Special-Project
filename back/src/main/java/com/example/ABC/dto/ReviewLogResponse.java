
package com.example.ABC.dto;

import java.time.LocalDateTime;

import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class ReviewLogResponse {

    private Long id;

    // APPROVE / REJECT
    private String action;

    // 審核意見
    private String comment;

    // 審核時間
    private LocalDateTime createdAt;

    // 審核者姓名
    private String reviewerName;

    // 審核者 Email
    private String reviewerEmail;
}
