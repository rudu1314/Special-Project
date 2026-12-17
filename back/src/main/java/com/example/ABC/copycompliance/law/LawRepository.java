package com.example.ABC.copycompliance.law;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

/** 法規主檔資料存取（MySQL laws）。 */
public interface LawRepository extends JpaRepository<LawEntity, Long> {

    Optional<LawEntity> findByLawName(String lawName);
}
