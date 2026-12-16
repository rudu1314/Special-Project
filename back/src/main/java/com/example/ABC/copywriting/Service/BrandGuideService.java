package com.example.ABC.copywriting.Service;

import java.util.List;

import org.springframework.stereotype.Service;

import com.example.ABC.copywriting.Dto.CategoryBrandGuideResponse;
import com.example.ABC.copywriting.Dto.UpdateCategoryBrandGuideRequest;
import com.example.ABC.copywriting.Repository.CategoryRepository;
import com.example.ABC.entity.Category;

import jakarta.transaction.Transactional;

@Service
public class BrandGuideService {
 private final CategoryRepository categoryRepository ;
 
 public BrandGuideService(CategoryRepository categoryRepository) {
	 this.categoryRepository=categoryRepository;
 }
 
 
 @Transactional
 public List <CategoryBrandGuideResponse> getCategory() {
	 
	 return categoryRepository.findAll()
	            .stream()
	            .map(category -> new CategoryBrandGuideResponse(
	                    category.getId(),
	                    category.getCode(),
	                    category.getName(),
	                    category.getLegalSummary(),
	                    category.getBrandGuide(),
	                    category.getEnabled()
	            ))
	            .toList();
 };
 
 @Transactional
 public CategoryBrandGuideResponse updateBrandGuide(
         Long categoryId,
         UpdateCategoryBrandGuideRequest request) {

     if (request == null) {
         throw new IllegalArgumentException("更新資料不可為空");
     }

     Category category = categoryRepository.findById(categoryId)
             .orElseThrow(() ->
                     new IllegalArgumentException("找不到此商品類別"));

     category.setBrandGuide(request.brandGuide());

     Category savedCategory = categoryRepository.save(category);

     return toResponse(savedCategory);
 }
 
 private CategoryBrandGuideResponse toResponse(Category category) {
     return new CategoryBrandGuideResponse(
             category.getId(),
             category.getCode(),
             category.getName(),
             category.getLegalSummary(),
             category.getBrandGuide(),
             category.getEnabled()
     );
 }
 
 
}
