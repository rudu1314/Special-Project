
package com.example.ABC.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.ABC.entity.Copy;

public interface CopyRepository extends JpaRepository<Copy, Long> {

    // 確認文案是否屬於指定商品建立者
    Optional<Copy> findByIdAndProductCreatedByEmail(
            Long id, String email);
}
