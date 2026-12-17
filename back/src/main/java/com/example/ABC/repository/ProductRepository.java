
package com.example.ABC.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.ABC.entity.Product;

public interface ProductRepository extends JpaRepository<Product, Long> {

}
