package com.ssafy.bilim.auth.controller;

import com.ssafy.bilim.auth.dto.LoginRequest;
import com.ssafy.bilim.auth.dto.LoginResponse;
import com.ssafy.bilim.auth.dto.TokenRefreshRequest;
import com.ssafy.bilim.auth.dto.TokenRefreshResponse;
import com.ssafy.bilim.auth.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    // 로그인
    @Operation(summary = "로그인")
    @PostMapping("/login")
    public LoginResponse login (@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    // refresh token 갱신
    @Operation(summary = "refresh token 갱신")
    @PostMapping("/refresh")
    public ResponseEntity<TokenRefreshResponse> refresh(@Valid @RequestBody TokenRefreshRequest request) {
        // TODO #2: 토큰 갱신 서비스 연결
        return ResponseEntity.status(501).build();
    }
}
