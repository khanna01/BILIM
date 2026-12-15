package com.ssafy.bilim.auth.controller;

import com.ssafy.bilim.auth.dto.LoginRequest;
import com.ssafy.bilim.auth.dto.LoginResponse;
import com.ssafy.bilim.auth.dto.TokenRefreshRequest;
import com.ssafy.bilim.auth.dto.TokenRefreshResponse;
import com.ssafy.bilim.auth.service.AuthService;
import com.ssafy.bilim.global.security.AuthenticatedMember;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "인증", description = "로그인, 토큰 갱신 및 로그아웃 API")
@RestController
@RequestMapping("api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    // 로그인
    @Operation(summary = "로그인")
    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    // refresh token 갱신
    @Operation(summary = "토큰 갱신",
            description = "Authorization 헤더를 제외하고 JSON 본문에 refreshToken을 보냅니다. 갱신 후에는 새 토큰을 사용합니다.")
    @PostMapping("/refresh")
    public TokenRefreshResponse refresh(@Valid @RequestBody TokenRefreshRequest request) {
        return authService.refresh(request);
    }

    // 로그아웃
    @Operation(summary = "로그아웃")
    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@AuthenticationPrincipal AuthenticatedMember member) {
        authService.logout(member.getMemberId(), member.getSessionId());
    }
}
