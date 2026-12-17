package com.example.ABC.copycompliance.compliance;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ComplianceCaseRepository extends JpaRepository<ComplianceCase, Long> {
    List<ComplianceCase> findByCategory_IdAndEnabledTrueAndReviewedTrueOrderByIdAsc(Long categoryId);
    long countByCategory_IdAndEnabledTrueAndReviewedTrue(Long categoryId);
}
