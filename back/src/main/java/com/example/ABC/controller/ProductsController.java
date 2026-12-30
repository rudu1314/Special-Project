package com.example.ABC.controller;

import java.util.List;

import com.example.ABC.entity.Product;
import com.example.ABC.entity.Category;
import com.example.ABC.entity.User;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ProductsController {

    private final EntityManager entityManager;

    public ProductsController(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @GetMapping(path = "/api/products", produces = MediaType.APPLICATION_JSON_VALUE)
    @Transactional
    public ResponseEntity<List<ProductListResponse>> listProducts() {
        List<Product> products = entityManager.createQuery(
                "select p from Product p join fetch p.category join fetch p.createdBy order by p.id desc",
                Product.class)
            .getResultList();

        List<ProductListResponse> results = products.stream()
            .map(product -> new ProductListResponse(
                product.getId(), product.getName(), product.getCategory().getName(),
                product.getChannel(), product.getCreatedBy().getName()))
            .toList();
        return ResponseEntity.ok(results);
    }

    @GetMapping(path = "/api/products/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    @Transactional
    public ResponseEntity<?> getProduct(@PathVariable("id") Long id) {
        List<Product> matches = entityManager.createQuery(
                "select p from Product p join fetch p.category where p.id = :id", Product.class)
            .setParameter("id", id)
            .getResultList();
        if (matches.isEmpty()) return ResponseEntity.notFound().build();

        Product product = matches.get(0);
        return ResponseEntity.ok(new ProductDetailsResponse(
            product.getId(), product.getName(), product.getCategory().getName(),
            product.getChannel(), product.getSpec(), product.getIngredients(),
            product.getOrigin(), product.getSellingPoints(), product.getCategory().getId()));
    }

    @PostMapping(
        path = "/api/products/edit",
        consumes = MediaType.APPLICATION_JSON_VALUE,
        produces = MediaType.APPLICATION_JSON_VALUE
    )
    @Transactional
    public ResponseEntity<?> editProduct(@RequestBody ProductEditRequest request) {
        if (request == null || request.id() == null) {
            return ResponseEntity.badRequest().body(new ErrorResponse("編輯商品時必須提供商品 ID"));
        }
        Product product = entityManager.find(Product.class, request.id());
        if (product == null) return ResponseEntity.notFound().build();

        ResponseEntity<?> validationError = validateProductRequest(request);
        if (validationError != null) return validationError;
        Category category = findCategory(request.category());
        if (category == null) return ResponseEntity.badRequest().body(new ErrorResponse("找不到指定品類"));

        applyProductDetails(product, request, category);
        entityManager.flush();
        return ResponseEntity.ok(new ProductListResponse(
            product.getId(), product.getName(), product.getCategory().getName(),
            product.getChannel(), product.getCreatedBy().getName()));
    }

    @PostMapping(
        path = "/api/products/create",
        consumes = MediaType.APPLICATION_JSON_VALUE,
        produces = MediaType.APPLICATION_JSON_VALUE
    )
    @Transactional
    public ResponseEntity<?> createProduct(@RequestBody ProductCreateRequest request) {
        ResponseEntity<?> validationError = validateProductRequest(request);
        if (validationError != null) return validationError;
        Category category = findCategory(request.category());
        if (category == null) return ResponseEntity.badRequest().body(new ErrorResponse("找不到指定品類"));

        List<User> users = entityManager.createQuery(
                "select u from User u order by u.id", User.class)
            .setMaxResults(1)
            .getResultList();
        if (users.isEmpty()) {
            return ResponseEntity.badRequest().body(new ErrorResponse("找不到可用的建立者帳號"));
        }

        Product product = new Product();
        product.setCreatedBy(users.get(0));
        applyProductDetails(product, request, category);
        entityManager.persist(product);
        entityManager.flush();
        return ResponseEntity.ok(new ProductListResponse(
            product.getId(), product.getName(), product.getCategory().getName(),
            product.getChannel(), product.getCreatedBy().getName()));
    }

    private ResponseEntity<?> validateProductRequest(ProductDetailsRequest request) {
        if (request == null || request.name() == null || request.name().isBlank()
                || request.category() == null || request.category().isBlank()
                || request.channel() == null || request.channel().isBlank()) {
            return ResponseEntity.badRequest().body(new ErrorResponse("請提供品名、品類與通路"));
        }
        return null;
    }

    private Category findCategory(String name) {
        List<Category> categories = entityManager.createQuery(
                "select c from Category c where c.name = :name", Category.class)
            .setParameter("name", name)
            .getResultList();
        return categories.isEmpty() ? null : categories.get(0);
    }

    private void applyProductDetails(Product product, ProductDetailsRequest request, Category category) {
        product.setName(request.name().trim());
        product.setCategory(category);
        product.setChannel(request.channel());
        product.setSpec(request.spec());
        product.setIngredients(request.ingredients());
        product.setOrigin(request.origin());
        product.setSellingPoints(request.sellingPoints());
    }

    public record ProductListResponse(
        Long id, String name, String category, String channel, String createdBy) { }

    public record ProductDetailsResponse(
        Long id, String name, String category, String channel, String spec,
        String ingredients, String origin, List<String> sellingPoints, Long categoryId) { }

    public interface ProductDetailsRequest {
        String name(); String category(); String channel(); String spec();
        String ingredients(); String origin(); List<String> sellingPoints();
    }

    public record ProductEditRequest(
        Long id, String name, String category, String channel, String spec,
        String ingredients, String origin, List<String> sellingPoints) implements ProductDetailsRequest { }

    public record ProductCreateRequest(
        String name, String category, String channel, String spec,
        String ingredients, String origin, List<String> sellingPoints) implements ProductDetailsRequest { }

    public record ErrorResponse(String message) { }
}
