package com.example.ABC.copywriting.Repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.ABC.entity.Product;

public interface ProductRepository extends JpaRepository<Product, Long> {

}
