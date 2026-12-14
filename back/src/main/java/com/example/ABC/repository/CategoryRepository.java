
package com.example.ABC.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import com.example.ABC.entity.Category;

public interface CategoryRepository extends JpaRepository<Category, Long> {
}
