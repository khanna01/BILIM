package com.ssafy.bilim.auth.dto;

public record TokenRefreshResponse(String accessToken, String refreshToken) {
    @Override
    public String toString() {
        return "TokenRefreshResponse[redacted]";
    }
}
