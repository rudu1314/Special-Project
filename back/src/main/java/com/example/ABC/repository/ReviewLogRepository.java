package com.example.ABC.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.example.ABC.entity.ReviewLog;

public interface ReviewLogRepository extends JpaRepository<ReviewLog, Long> {

    @EntityGraph(attributePaths = {"reviewer"})
    List<ReviewLog> findByCopyId(Long copyId);

    // 取得指定文案最近一次的退回紀錄
    Optional<ReviewLog> findTopByCopyIdAndActionOrderByCreatedAtDesc(
            Long copyId, String action);
}