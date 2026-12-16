package com.ssafy.bilim.global.config;

import com.ssafy.bilim.auth.service.AuthenticationService;
import com.ssafy.bilim.global.security.JwtAccessDeniedHandler;
import com.ssafy.bilim.global.security.JwtAuthenticationEntryPoint;
import com.ssafy.bilim.global.security.JwtAuthenticationFilter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@EnableWebSecurity
@Configuration
public class SecurityConfig {

    // 비밀번호 해시 및 검증
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    // HTTP 요청 접근 권한 설정
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http,
                                                   AuthenticationService authenticationService,
                                                   JwtAuthenticationEntryPoint jwtAuthenticationEntryPoint,
                                                   JwtAccessDeniedHandler jwtAccessDeniedHandler) throws Exception {
        http
            .authorizeHttpRequests(auth -> auth
                // 1. 공개 API
                .requestMatchers(
                    "/swagger-ui/**",
                    "/swagger-ui.html",
                    "/v3/api-docs/**"
                ).permitAll()
                .requestMatchers(HttpMethod.POST, "/api/v1/members").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/v1/auth/login").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/v1/auth/refresh").permitAll()

                // 2. 관리자 전용 API
                .requestMatchers("/api/v1/admin/**").hasRole("ADMIN")

                // 3. 회원 전용 API
                .requestMatchers("/api/v1/rentals/**").hasRole("MEMBER")

                // 4. 회원·관리자 공통 API
                .anyRequest().authenticated()
            );

        // STATELESS 설정
        http.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS));

        // csrf 비활성화
        http.csrf(csrf -> csrf.disable());

        // 인증, 인가 실패 예외 처리 객체 등록
        http.exceptionHandling(exception -> exception
                .authenticationEntryPoint(jwtAuthenticationEntryPoint)
                .accessDeniedHandler(jwtAccessDeniedHandler));

        // 접근 권한 검사 전에 JWT 기반 사용자 인증을 처리하도록 필터 등록
        var jwtFilter = new JwtAuthenticationFilter(authenticationService, jwtAuthenticationEntryPoint);
        http.addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }
}
