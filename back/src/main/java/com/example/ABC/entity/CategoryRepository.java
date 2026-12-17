package com.example.ABC.entity;

import java.util.Optional;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

/** 品類資料存取（MySQL categories）。 */
public interface CategoryRepository extends JpaRepository<Category, Long> {

    Optional<Category> findByCode(String code);

    List<Category> findByEnabledTrueOrderByNameAsc();
}
