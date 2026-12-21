package com.ssafy.bilim.global.config;

import com.ssafy.bilim.auth.service.AuthenticationService;
import com.ssafy.bilim.global.security.JwtAccessDeniedHandler;
import com.ssafy.bilim.global.security.JwtAuthenticationEntryPoint;
import com.ssafy.bilim.global.security.JwtAuthenticationFilter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Qualifier;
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
import org.springframework.web.servlet.HandlerExceptionResolver;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.Arrays;
import java.util.List;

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
                                                   JwtAccessDeniedHandler jwtAccessDeniedHandler,
                                                   CorsConfigurationSource corsConfigurationSource,
                                                   @Qualifier("handlerExceptionResolver") HandlerExceptionResolver exceptionResolver) throws Exception {
        http
            .authorizeHttpRequests(auth -> auth
                // Swagger 접근 허용
                .requestMatchers(
                    "/swagger-ui/**",
                    "/swagger-ui.html",
                    "/v3/api-docs/**"
                ).permitAll()

                // 회원가입 및 로그인 접근 허용
                .requestMatchers(HttpMethod.POST, "/api/v1/members").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/v1/auth/login").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/v1/auth/refresh").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/v1/auth/password-reset/request",
                        "/api/v1/auth/password-reset/confirm").permitAll()

                // 구글 로그인: GET은 버튼에 쓰는 앱 ID, POST는 로그인
                .requestMatchers(HttpMethod.GET, "/api/v1/auth/google").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/v1/auth/google").permitAll()

                // 물품·프로필 사진 파일: <img src>는 토큰을 보낼 수 없어 공개 (주소는 추측할 수 없는 UUID)
                .requestMatchers(HttpMethod.GET, "/api/v1/item-images/*", "/api/v1/profile-images/*").permitAll()

                // 2. 관리자 전용 API
                .requestMatchers("/api/v1/admin/**").hasRole("ADMIN")

                // 3. 회원 전용 API
                .requestMatchers("/api/v1/rentals/**", "/api/v1/chat").hasRole("MEMBER")

                // 4. 회원·관리자 공통 API
                .anyRequest().authenticated()
            );

        // STATELESS 설정
        http.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS));

        // cors 설정
        http.cors(cors -> cors.configurationSource(corsConfigurationSource));

        // csrf 비활성화
        http.csrf(csrf -> csrf.disable());

        // 인증, 인가 실패 예외 처리 객체 등록
        http.exceptionHandling(exception -> exception
                .authenticationEntryPoint(jwtAuthenticationEntryPoint)
                .accessDeniedHandler(jwtAccessDeniedHandler));

        // 접근 권한 검사 전에 JWT 기반 사용자 인증을 처리하도록 필터 등록
        var jwtFilter = new JwtAuthenticationFilter(authenticationService, jwtAuthenticationEntryPoint, exceptionResolver);
        http.addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    // CORS 설정
    @Bean
    public CorsConfigurationSource corsConfigurationSource(@Value("${bilim.cors.allowed-origins}") String allowedOrigins) {
        CorsConfiguration configuration = new CorsConfiguration();

        // 허용할 프론트엔드 origin
        configuration.setAllowedOrigins(
                Arrays.stream(allowedOrigins.split(","))
                        .map(String::trim)
                        .filter(origin -> !origin.isBlank())
                        .toList());

        // 허용할 HTTP Method
        configuration.setAllowedMethods(
                List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));

        // 허용할 요청 헤더
        configuration.setAllowedHeaders(
                List.of("Authorization", "Content-Type"));

        // 인증 쿠키 미사용으로 비활성화
        configuration.setAllowCredentials(false);

        // preflight 요청 결과 캐싱 시간 - 1시간까지 캐싱
        configuration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();

        source.registerCorsConfiguration("/api/**", configuration);

        return source;
    }
}
