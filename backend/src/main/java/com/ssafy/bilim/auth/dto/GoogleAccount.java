package com.ssafy.bilim.auth.dto;

// 검증을 마친 구글 ID 토큰에서 꺼낸 계정 정보. subject는 바뀌지 않는 구글 계정 번호이고, email은 바뀔 수 있다.
public record GoogleAccount(String subject, String email, String name) {
    @Override
    public String toString() {
        return "GoogleAccount[redacted]";
    }
}
