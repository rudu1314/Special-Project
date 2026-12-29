
package com.example.ABC.controller;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.bind.annotation.PathVariable;

import com.example.ABC.entity.Category;
import com.example.ABC.entity.Product;
import com.example.ABC.entity.User;
import com.example.ABC.repository.CategoryRepository;
import com.example.ABC.repository.ProductRepository;
import com.example.ABC.repository.UserRepository;

@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final UserRepository userRepository;

    public ProductController(
            ProductRepository productRepository,
            CategoryRepository categoryRepository,
            UserRepository userRepository) {
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
        this.userRepository = userRepository;
    }

    // 商品清單
    @GetMapping
    @Transactional(readOnly = true)
    public ResponseEntity<List<ProductResponse>> getProducts() {

        List<ProductResponse> products = productRepository.findAll()
                .stream()
                .sorted(Comparator.comparing(
                        Product::getUpdatedAt,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .map(this::toResponse)
                .toList();

        return ResponseEntity.ok(products);
    }
 // 查詢單筆商品
    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    public ResponseEntity<ProductResponse> getProduct(
            @PathVariable("id") Long id) {

        Product product = productRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "找不到指定商品"));

        return ResponseEntity.ok(toResponse(product));
    }

    // 新增商品
    @PostMapping
    @Transactional
    public ResponseEntity<ProductResponse> createProduct(
            @RequestBody ProductRequest request,
            Authentication authentication) {

        if (request.name() == null || request.name().isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "商品名稱不可為空");
        }

        if (request.categoryId() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "請選擇商品分類");
        }

        if (request.channel() == null || request.channel().isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "請選擇銷售通路");
        }

        Category category = categoryRepository.findById(request.categoryId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "找不到指定商品分類"));

        if (authentication == null
                || !authentication.isAuthenticated()
                || "anonymousUser".equals(authentication.getName())) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED, "登入失效，請重新登入後再儲存商品");
        }

        User user = userRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "找不到登入使用者"));

        Product product = new Product();
        product.setName(request.name().trim());
        product.setCategory(category);
        product.setSpec(request.spec());
        product.setIngredients(request.ingredients());
        product.setOrigin(request.origin());
        product.setSellingPoints(request.sellingPoints());
        product.setChannel(request.channel());
        product.setCreatedBy(user);

        Product savedProduct = productRepository.save(product);

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(toResponse(savedProduct));
    }

    private ProductResponse toResponse(Product product) {
        return new ProductResponse(
                product.getId(),
                product.getName(),
                product.getCategory().getId(),
                product.getCategory().getName(),
                product.getSpec(),
                product.getIngredients(),
                product.getOrigin(),
                product.getSellingPoints(),
                product.getChannel(),
                product.getCreatedBy().getName(),
                product.getUpdatedAt()
        );
    }

    // 新增商品時前端傳入的資料
    public record ProductRequest(
            String name,
            Long categoryId,
            String spec,
            String ingredients,
            String origin,
            List<String> sellingPoints,
            String channel
    ) {}

    // 回傳前端的商品資料
    public record ProductResponse(
            Long id,
            String name,
            Long categoryId,
            String categoryName,
            String spec,
            String ingredients,
            String origin,
            List<String> sellingPoints,
            String channel,
            String createdByName,
            LocalDateTime updatedAt
    ) {}
}
