
package com.example.ABC.config;

import java.util.List;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import com.example.ABC.security.JwtAuthenticationFilter;

@Configuration
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;

    public SecurityConfig(JwtAuthenticationFilter jwtAuthenticationFilter) {
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http
                .cors(Customizer.withDefaults())
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session ->
                        session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(auth -> auth

                        // 登入與註冊
                        .requestMatchers("/api/auth/**").permitAll()
                     // 商品 API（目前開發測試暫時開放）
                        .requestMatchers("/api/products/**").permitAll()
                     // 送審必須登入
                        .requestMatchers(HttpMethod.POST, "/copies/*/submit")
                        .authenticated()
                        // FR-04 文案檢核及公開功能（暫時保留原本設定）
                        .requestMatchers(
                                "/",
                                "/index.html",
                                "/favicon.ico",
                                "/error",
                                "/api/v1/compliance/**",
                                "/api/v1/**",  //測試階段permitAll, 後續應將其限制為ADMIN可以才能操作
                                "/copies/**",
                                "/categories/**",
                                "/templates/**",
                                "/api/copies-import/**"
                        ).permitAll()

                        // 文案審核：只有 REVIEWER、ADMIN
                        .requestMatchers(HttpMethod.POST, "/api/copies/*/review")
                        .hasAnyRole("REVIEWER", "ADMIN")

                        .requestMatchers(HttpMethod.GET, "/api/copies/*/reviews")
                        .hasAnyRole("REVIEWER", "ADMIN")

                        // 文案匯出：必須登入，是否 APPROVED 仍由 ExportService 檢查
                        .requestMatchers("/api/copies/*/export/**")
                        .authenticated()

                        // FR-08
                        .requestMatchers(HttpMethod.GET, "/api/v1/**")
                        .hasAnyRole("REVIEWER", "ADMIN")

                        // 其他 API 都必須登入
                        .anyRequest().authenticated()
                )
                .addFilterBefore(
                        jwtAuthenticationFilter,
                        UsernamePasswordAuthenticationFilter.class
                )
                .build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();

        configuration.setAllowedOrigins(List.of("http://localhost:4200"));

        configuration.setAllowedMethods(
                List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
        );

        configuration.setAllowedHeaders(
                List.of("Content-Type", "Authorization")
        );

        UrlBasedCorsConfigurationSource source =
                new UrlBasedCorsConfigurationSource();

        source.registerCorsConfiguration("/**", configuration);

        return source;
    }
}
