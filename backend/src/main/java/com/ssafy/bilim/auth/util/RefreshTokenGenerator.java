package com.ssafy.bilim.auth.util;

import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;

// refresh token 생성 및 해시 계산을 위한 클래스
@Component
public class RefreshTokenGenerator {

    // 난수 생성을 위한 객체
    private final SecureRandom secureRandom = new SecureRandom();

    // refresh token 생성 - 클라이언트 응답으로 쓸 것
    public String createRefreshToken() {
        // 32바이트 난수 저장 배열
        byte[] data = new byte[32];
        // 난수 생성
        secureRandom.nextBytes(data);
        // 문자열로 변환
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(data);

        return token;
    }

    // refresh token을 해시화 - DB에 저장용
    public byte[] hashRefreshToken(String refreshToken) {
        try {
            MessageDigest messageDigest = MessageDigest.getInstance("SHA-256");
            // 바이트 배열로 변환
            byte[] data = refreshToken.getBytes(StandardCharsets.UTF_8);
            // 해시 계산 후 반환
            return messageDigest.digest(data);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 알고리즘을 사용할 수 없습니다.", e);
        }
    }
}
