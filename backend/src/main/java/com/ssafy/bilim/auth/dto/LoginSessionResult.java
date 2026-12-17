package com.ssafy.bilim.auth.dto;

public record LoginSessionResult(Long sessionId, String refreshToken, Long memberId) {
    @Override
    public String toString() {
        return "LoginSessionResult[redacted]";
    }
}
