package com.ssafy.bilim.global.security;

import com.ssafy.bilim.global.exception.ErrorCode;
import com.ssafy.bilim.global.exception.ErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

// 인가 실패 예외 처리 구현 - 403 Forbidden
// 접근 거부 처리 인터페이스 AccessDeniedHandler 구현!
@Component
@RequiredArgsConstructor
public class JwtAccessDeniedHandler implements AccessDeniedHandler {

    // java 객체 -> json 변환 위한 객체
    private final ObjectMapper objectMapper;

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response, AccessDeniedException accessDeniedException) throws IOException {
        ErrorCode errorCode = ErrorCode.FORBIDDEN;

        // 403 상태 코드 설정
        response.setStatus(errorCode.getStatus().value());
        // JSON 응답 형식으로 설정
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        // UTF-8 인코딩
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        objectMapper.writeValue(response.getOutputStream(), ErrorResponse.from(errorCode));
    }
}
