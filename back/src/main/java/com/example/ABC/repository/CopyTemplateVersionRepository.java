package com.example.ABC.repository;


import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.ABC.entity.CopyTemplateVersion;

public interface CopyTemplateVersionRepository
        extends JpaRepository<CopyTemplateVersion, Long> {

    List<CopyTemplateVersion> findByTemplate_IdOrderByVersionNoDesc(
            Long templateId);
}
