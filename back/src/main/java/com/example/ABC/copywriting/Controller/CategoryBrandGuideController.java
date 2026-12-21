package com.example.ABC.copywriting.Controller;

import java.util.List;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.ABC.copywriting.Dto.CategoryBrandGuideResponse;
import com.example.ABC.copywriting.Dto.UpdateCategoryBrandGuideRequest;
import com.example.ABC.copywriting.Service.BrandGuideService;

@RestController
@RequestMapping("/categories")
public class CategoryBrandGuideController {
	private final BrandGuideService brandGuideService;
	
	public CategoryBrandGuideController(BrandGuideService brandGuideService) {
		this.brandGuideService=brandGuideService;
	};

	@PostMapping
	public List<CategoryBrandGuideResponse> getCategory() {
		return brandGuideService.getCategory();
	};
	
	@PutMapping("/{id}/brand-guide")
	public CategoryBrandGuideResponse updateBrandGuide(
	        @PathVariable("id") Long id,
	        @RequestBody UpdateCategoryBrandGuideRequest request) {
	    return brandGuideService.updateBrandGuide(id, request);
	}
}
