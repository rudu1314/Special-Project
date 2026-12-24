
package com.example.ABC.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import com.example.ABC.dto.LoginRequest;
import com.example.ABC.dto.LoginResponse;
import com.example.ABC.entity.User;
import com.example.ABC.repository.UserRepository;
import com.example.ABC.service.AuthService;
import com.example.ABC.service.UserService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/auth")
@CrossOrigin(origins = "http://localhost:4200")
public class AuthController {

    private final AuthService authService;
    private final UserService userService;
    private final UserRepository userRepository;

    public AuthController(
            AuthService authService,
            UserService userService,
            UserRepository userRepository) {

        this.authService = authService;
        this.userService = userService;
        this.userRepository = userRepository;
    }

    // 註冊
    @PostMapping("/register")
    public ResponseEntity<?> register(@RequestBody RegisterRequest request) {
        try {
            User user = userService.register(
                    request.name(),
                    request.email(),
                    request.password()
            );

            return ResponseEntity.status(HttpStatus.CREATED).body(
                    new LoginResponse(
                            null,
                            user.getId(),
                            user.getName(),
                            user.getEmail(),
                            user.getRole()
                    )
            );

        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    // 登入
    @PostMapping("/login")
    public ResponseEntity<?> login(
            @Valid @RequestBody LoginRequest request) {

        try {
            LoginResponse response = authService.login(request);
            return ResponseEntity.ok(response);

        } catch (RuntimeException e) {
            return ResponseEntity
                    .status(HttpStatus.UNAUTHORIZED)
                    .body("Email 或密碼錯誤");
        }
    }

    // 取得目前登入者資料
    @GetMapping("/me")
    public ResponseEntity<?> getCurrentUser(
            Authentication authentication) {

        if (authentication == null
                || !authentication.isAuthenticated()
                || "anonymousUser".equals(authentication.getName())) {
            return ResponseEntity
                    .status(HttpStatus.UNAUTHORIZED)
                    .body("尚未登入");
        }

        User user = userRepository.findByEmail(authentication.getName())
                .orElseThrow(() ->
                        new RuntimeException("找不到使用者"));

        return ResponseEntity.ok(
                new LoginResponse(
                        null,
                        user.getId(),
                        user.getName(),
                        user.getEmail(),
                        user.getRole()
                )
        );
    }

    // 註冊資料格式
    public record RegisterRequest(
            String name,
            String email,
            String password
    ) {}
}
