package com.example.ABC.copywriting.Service;

import org.springframework.stereotype.Service;

import com.example.ABC.copywriting.Dto.GenerateCopyRequest;
import com.example.ABC.copywriting.Dto.GeneratedCopyResponse;
import com.example.ABC.copywriting.Repository.CopyRepository;
import com.example.ABC.copywriting.Repository.CopyTemplateRepository;
import com.example.ABC.copywriting.Repository.CopyVersionRepository;
import com.example.ABC.copywriting.Repository.ProductRepository;

import jakarta.transaction.Transactional;


@Service
public class CopyGenerationService {

    private final ProductRepository productRepository;
    private final CopyTemplateRepository copyTemplateRepository;
    private final CopyRepository copyRepository;
    private final CopyVersionRepository copyVersionRepository;
    
    public CopyGenerationService(ProductRepository productRepository,
    		CopyTemplateRepository copyTemplateRepository,
    		CopyRepository copyRepository,
    		CopyVersionRepository copyVersionRepository) {
    	this.productRepository=productRepository;
    	this.copyTemplateRepository=copyTemplateRepository;
    	this.copyRepository=copyRepository;
    	this.copyVersionRepository=copyVersionRepository;
    }
    
    @Transactional
    public GeneratedCopyResponse generate(GenerateCopyRequest request) {}
    
}
