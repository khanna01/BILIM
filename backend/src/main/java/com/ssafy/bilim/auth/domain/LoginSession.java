package com.ssafy.bilim.auth.domain;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

// 로그인 세션을 위한 객체
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class LoginSession {
    private Long id; // 세션 id
    private Long memberId;
    private byte[] tokenHash;
    private LocalDateTime expiresAt;
    private LocalDateTime revokedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    // db 자동생성과 필수가 아닌건 제외
    public LoginSession(Long memberId, byte[] tokenHash, LocalDateTime expiresAt) {
        this.memberId = memberId;
        this.tokenHash = tokenHash;
        this.expiresAt = expiresAt;
    }
}
