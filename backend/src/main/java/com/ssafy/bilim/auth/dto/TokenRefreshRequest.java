package com.ssafy.bilim.auth.dto;

import jakarta.validation.constraints.NotBlank;

public record TokenRefreshRequest(@NotBlank(message = "리프레시 토큰을 입력해주세요.") String refreshToken) {
    @Override
    public String toString() {
        return "TokenRefreshRequest[redacted]";
    }
}
