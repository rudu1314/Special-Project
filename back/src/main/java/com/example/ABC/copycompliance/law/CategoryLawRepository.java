package com.example.ABC.copycompliance.law;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface CategoryLawRepository extends JpaRepository<CategoryLaw, Long> {
    List<CategoryLaw> findByCategory_IdAndEnabledTrueOrderByIdAsc(Long categoryId);
    long countByCategory_IdAndEnabledTrue(Long categoryId);
    boolean existsByCategory_IdAndLaw_Id(Long categoryId, Long lawId);
}
