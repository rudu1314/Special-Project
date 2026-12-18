package com.example.ABC.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http
                // 檢核 API 與文案生成 API 免 CSRF
                .csrf(csrf -> csrf.ignoringRequestMatchers(
                        "/api/v1/compliance/**", "/copies/**", "/categories/**", "/templates/**"))
                .formLogin(AbstractHttpConfigurer::disable)
                // 文案生成端點需登入，保留 HTTP Basic（正式接 JWT 時改掉）
                .httpBasic(Customizer.withDefaults())
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/", "/index.html", "/favicon.ico", "/error", "/api/v1/compliance/**").permitAll()
                        .anyRequest().authenticated())
                .build();
    }
}
