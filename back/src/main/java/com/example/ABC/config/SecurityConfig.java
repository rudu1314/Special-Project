package com.example.ABC.config;

import java.util.List;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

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
                			    "/api/v1/**",
                			    "/api/copies-import/**",
                			    "/copies/**",
                			    "/templates/**",
                			    "/products"
                			).permitAll()
                        .anyRequest().authenticated())
                .build();
    
}

@Bean
public CorsConfigurationSource corsConfigurationSource() {
    CorsConfiguration configuration = new CorsConfiguration();
    configuration.setAllowedOrigins(List.of("http://localhost:4200"));
    configuration.setAllowedMethods(List.of("GET", "POST", "OPTIONS"));
    configuration.setAllowedHeaders(List.of("Content-Type", "Authorization"));

    UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
    source.registerCorsConfiguration("/api/copies-import/**", configuration);
    return source;
        
        
        
    }
    
    
}





