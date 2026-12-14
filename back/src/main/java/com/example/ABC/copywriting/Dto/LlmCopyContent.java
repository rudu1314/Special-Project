package com.example.ABC.copywriting.Dto;

import java.util.List;

public record LlmCopyContent( String title,
        List<String> bullets,
        String description) {

}
