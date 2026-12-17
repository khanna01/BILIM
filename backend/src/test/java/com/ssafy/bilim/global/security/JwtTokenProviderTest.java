package com.ssafy.bilim.global.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.io.Encoders;
import io.jsonwebtoken.security.SignatureException;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import javax.crypto.SecretKey;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;

class JwtTokenProviderTest {
    private final SecretKey key = Jwts.SIG.HS256.key().build();
    private final JwtTokenProvider provider =
            new JwtTokenProvider(3, Encoders.BASE64.encode(key.getEncoded()));

    @Test
    void returnsMemberAndSessionIdsAfterVerification() {
        String token = provider.createAccessToken(15L, 102L);

        Claims claims = provider.getClaims(token);

        assertEquals("15", claims.getSubject());
        assertEquals(102L, claims.get("sid", Long.class));
    }

    @Test
    void usesConfiguredLifetimeInMinutes() {
        Claims claims = provider.getClaims(provider.createAccessToken(15L, 102L));

        long seconds = Duration.between(
                claims.getIssuedAt().toInstant(), claims.getExpiration().toInstant()).toSeconds();
        // 발급 시각과 만료 시각을 따로 읽고 JWT에 초 단위로 기록한다.
        assertTrue(seconds >= 179 && seconds <= 180, "토큰 수명(초) = " + seconds);
    }

    @Test
    void rejectsExpiredToken() {
        Instant now = Instant.now();
        String expired = Jwts.builder()
                .subject("15")
                .claim("sid", 102L)
                .issuedAt(Date.from(now.minusSeconds(240)))
                .expiration(Date.from(now.minusSeconds(60)))
                .signWith(key)
                .compact();

        assertThrows(ExpiredJwtException.class, () -> provider.getClaims(expired));
    }

    @Test
    void rejectsChangedPayload() {
        String original = provider.createAccessToken(15L, 102L);
        String other = provider.createAccessToken(16L, 102L);
        // 원본 서명을 유지하고 회원 ID가 다른 페이로드만 교체한다.
        String[] parts = original.split("\\.");
        parts[1] = other.split("\\.")[1];
        String changed = String.join(".", parts);

        assertThrows(SignatureException.class, () -> provider.getClaims(changed));
    }

    @Test
    void rejectsTokenSignedWithAnotherKey() {
        SecretKey otherKey = Jwts.SIG.HS256.key().build();
        JwtTokenProvider other = new JwtTokenProvider(3, Encoders.BASE64.encode(otherKey.getEncoded()));
        String token = other.createAccessToken(15L, 102L);

        assertThrows(SignatureException.class, () -> provider.getClaims(token));
    }

    @Test
    void rejectsMalformedToken() {
        assertThrows(MalformedJwtException.class, () -> provider.getClaims("not-a-jwt"));
    }

    @ParameterizedTest
    @NullAndEmptySource
    void rejectsMissingToken(String token) {
        assertThrows(IllegalArgumentException.class, () -> provider.getClaims(token));
    }
}
