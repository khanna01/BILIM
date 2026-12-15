package com.ssafy.bilim.auth.dto;

public record LoginResponse(String accessToken, String refreshToken) {
    @Override
    public String toString() {
        return "LoginResponse[redacted]";
    }
}
