
package com.example.ABC.dto;

import java.time.LocalDateTime;
import java.util.List;

import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class CopyVersionResponse {

    private Long copyId;

    private Long productId;

    private Integer versionNo;

    private String title;

    private List<String> bullets;

    private String description;

    // 版本建立時間
    private LocalDateTime createdAt;
}
