package com.example.ABC.dto;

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
}