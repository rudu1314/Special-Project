package com.example.ABC.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http
        		.csrf(csrf -> csrf.ignoringRequestMatchers(
        				  "/api/v1/compliance/**",
                          "/api/copies/**",
                          "/copies/**",
                          "/categories/**",
                          "/templates/**"
        		))
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(auth -> auth
                		.requestMatchers(
                			    "/",
                			    "/index.html",
                			    "/favicon.ico",
                			    "/error",
                			    "/api/v1/compliance/**",
                			    "/api/copies",
                			    "/api/copies/**",
                			    "/api/v1/**"
                			).permitAll()
                        .anyRequest().authenticated())
                .build();
    }
}


