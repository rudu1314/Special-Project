package com.example.ABC.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.ABC.entity.ComplianceFinding;

public interface ComplianceFindingRepository
        extends JpaRepository<ComplianceFinding, Long> {

    List<ComplianceFinding> findByCopyVersion_Copy_Id(Long copyId);

    List<ComplianceFinding> findByCopyVersion_Id(Long versionId);

    long countByCopyVersion_Copy_IdAndRiskLevel(
            Long copyId, String riskLevel);

    long countByCopyVersion_IdAndRiskLevel(
            Long versionId, String riskLevel);
}