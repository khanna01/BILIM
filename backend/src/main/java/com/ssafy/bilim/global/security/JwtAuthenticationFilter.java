package com.ssafy.bilim.global.security;

import com.ssafy.bilim.auth.service.AuthenticationService;
import com.ssafy.bilim.global.exception.BusinessException;
import com.ssafy.bilim.global.exception.ErrorCode;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.http.HttpHeaders;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;
import org.springframework.web.servlet.ModelAndView;

import java.io.IOException;
import java.util.List;

@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";

    private final AuthenticationService authenticationService;
    private final JwtAuthenticationEntryPoint jwtAuthenticationEntryPoint;

    // DB 장애 시 예외 처리를 위한 핸들러
    // GlobalExceptionHandler의 INTERNAL_SERVER_ERROR(500) 에러를 재사용하기 위해
    private final HandlerExceptionResolver exceptionResolver;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        // 헤더에서 토큰 가져오기
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header == null) {
            // 공개 경로 허용 여부는 SecurityFilterChain에서 결정한다.
            filterChain.doFilter(request, response);
            return;
        }

        AuthenticatedMember member;
        try {
            // 헤더에 토큰이 없거나 bearer로 시작하지 않으면 예외 처리
            if (!header.regionMatches(true, 0, BEARER_PREFIX, 0, BEARER_PREFIX.length())) {
                throw new BusinessException(ErrorCode.INVALID_ACCESS_TOKEN);
            }
            String token = header.substring(BEARER_PREFIX.length()).stripLeading();
            if (token.isBlank()) {
                throw new BusinessException(ErrorCode.INVALID_ACCESS_TOKEN);
            }
            // 인증된 사용자 객체 생성
            member = authenticationService.authenticate(token);
        } catch (BusinessException e) {
            // 인증 정보 초기화
            SecurityContextHolder.clearContext();
            jwtAuthenticationEntryPoint.writeErrorResponse(response, e.getErrorCode());
            return;
        } catch (Exception e) {
            // 인증 정보 초기화
            SecurityContextHolder.clearContext();
            // HandlerExceptionResolver를 사용해 예외 처리
            ModelAndView result = exceptionResolver.resolveException(request, response, null, e);
            // 예외 처리 못했다면 예외 전파
            if (result == null) {
                throw e;
            }
            return;
        }

        // 인증된 사용자 정보를 저장
        var authority = new SimpleGrantedAuthority("ROLE_" + member.role().name());
        var authentication = UsernamePasswordAuthenticationToken.authenticated(
                member, null, List.of(authority));
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);

        filterChain.doFilter(request, response);
    }
}
