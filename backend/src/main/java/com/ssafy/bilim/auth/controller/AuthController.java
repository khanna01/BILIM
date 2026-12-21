package com.ssafy.bilim.auth.controller;

import com.ssafy.bilim.auth.dto.GoogleClientIdResponse;
import com.ssafy.bilim.auth.dto.GoogleCredentialRequest;
import com.ssafy.bilim.auth.dto.LoginRequest;
import com.ssafy.bilim.auth.dto.LoginResponse;
import com.ssafy.bilim.auth.dto.PasswordResetMailRequest;
import com.ssafy.bilim.auth.dto.ResetPasswordRequest;
import com.ssafy.bilim.auth.dto.TokenRefreshRequest;
import com.ssafy.bilim.auth.dto.TokenRefreshResponse;
import com.ssafy.bilim.auth.service.AuthService;
import com.ssafy.bilim.auth.service.GoogleLoginService;
import com.ssafy.bilim.auth.service.PasswordResetService;
import com.ssafy.bilim.global.security.AuthenticatedMember;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "인증", description = "로그인, 토큰 갱신 및 로그아웃 API")
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final PasswordResetService passwordResetService;
    private final GoogleLoginService googleLoginService;

    // 로그인
    @Operation(summary = "로그인")
    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    // 구글 로그인
    @Operation(summary = "구글 로그인에 쓰는 앱 ID", description = "설정하지 않았으면 clientId가 null입니다. 화면은 구글 버튼을 숨깁니다.")
    @GetMapping("/google")
    public GoogleClientIdResponse getGoogleClientId() {
        return googleLoginService.getClientId();
    }

    @Operation(summary = "구글 로그인", description = "구글 버튼이 준 ID 토큰을 보냅니다. 처음이면 회원을 만듭니다. 응답은 로그인과 같습니다.")
    @PostMapping("/google")
    public LoginResponse loginWithGoogle(@Valid @RequestBody GoogleCredentialRequest request) {
        return googleLoginService.login(request.credential());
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
        authService.logout(member.memberId(), member.sessionId());
    }

    // 비밀번호 재설정 메일 요청
    @Operation(summary = "비밀번호 재설정 메일 요청",
            description = "가입된 이메일이면 재설정 링크를 보냅니다. 가입 여부와 관계없이 같은 응답을 줍니다.")
    @PostMapping("/password-reset/request")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void requestPasswordReset(@Valid @RequestBody PasswordResetMailRequest request) {
        passwordResetService.requestMail(request.email());
    }

    // 메일로 받은 토큰으로 새 비밀번호 저장
    @Operation(summary = "비밀번호 재설정", description = "성공하면 모든 기기의 로그인이 풀립니다. 토큰은 한 번만 쓸 수 있습니다.")
    @PostMapping("/password-reset/confirm")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        passwordResetService.resetPassword(request);
    }
}
