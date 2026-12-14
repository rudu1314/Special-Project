package com.example.ABC.copywriting.Controller;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.ABC.copywriting.Dto.GenerateCopyRequest;
import com.example.ABC.copywriting.Dto.GeneratedCopyResponse;
import com.example.ABC.copywriting.Service.CopyGenerationService;

@RestController
@RequestMapping("/copies")
public class CopyController {
	private final CopyGenerationService copygenerationservice;
	
	public CopyController(CopyGenerationService copygenerationservice) {
		this.copygenerationservice=copygenerationservice;
	};
	
	@PostMapping("/generate")
	public GeneratedCopyResponse generate(
            @RequestBody GenerateCopyRequest request) {
        return copygenerationservice.generate(request);
    }
	
}
