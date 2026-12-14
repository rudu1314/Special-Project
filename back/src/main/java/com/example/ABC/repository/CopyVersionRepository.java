
package com.example.ABC.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.ABC.entity.CopyVersion;

public interface CopyVersionRepository
        extends JpaRepository<CopyVersion, Long> {

    // 查詢商品文案目前指定的版本
    Optional<CopyVersion> findByCopyIdAndVersionNo(
            Long copyId, Integer versionNo);
}
