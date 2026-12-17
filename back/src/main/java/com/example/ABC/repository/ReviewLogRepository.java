
package com.example.ABC.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.ABC.entity.ReviewLog;

public interface ReviewLogRepository
        extends JpaRepository<ReviewLog, Long> {

    // 根據商品文案 ID 查詢審核紀錄
    List<ReviewLog> findByCopyId(Long copyId);
}
