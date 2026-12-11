package com.example.ABC.copywriting.Dto;

import java.util.List;

public record GeneratedCopyResponse( Long copyId,
	    Integer versionNo,
	    String title,
	    List<String> bullets,
	    String description) {

}
