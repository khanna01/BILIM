package com.ssafy.bilim.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.ssafy.bilim.auth.service.AuthenticationService;
import com.ssafy.bilim.global.exception.BusinessException;
import com.ssafy.bilim.global.exception.ErrorCode;
import com.ssafy.bilim.global.security.JwtTokenProvider;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Encoders;
import java.util.Date;
import javax.crypto.SecretKey;
import org.junit.jupiter.api.Test;

class AuthenticationServiceTest {
    private final SecretKey key = Jwts.SIG.HS256.key().build();
    private final JwtTokenProvider provider =
            new JwtTokenProvider(3, Encoders.BASE64.encode(key.getEncoded()));
    private final AuthenticationService service = new AuthenticationService(null, provider, null);

    private void assertFailure(ErrorCode expected, String token) {
        var error = assertThrows(BusinessException.class, () -> service.authenticate(token));
        assertEquals(expected, error.getErrorCode());
        assertEquals(expected.getMessage(), error.getMessage());
    }

    @Test
    void distinguishesMissingMalformedAndExpiredTokens() {
        assertFailure(ErrorCode.UNAUTHORIZED, null);
        assertFailure(ErrorCode.UNAUTHORIZED, " ");
        assertFailure(ErrorCode.INVALID_ACCESS_TOKEN, "invalid");
        String expired = Jwts.builder().subject("1").claim("sid", 2)
                .expiration(new Date(1000)).signWith(key).compact();
        assertFailure(ErrorCode.EXPIRED_ACCESS_TOKEN, expired);
        String other = Jwts.builder().subject("1").claim("sid", 2)
                .expiration(new Date(System.currentTimeMillis() + 60000))
                .signWith(Jwts.SIG.HS256.key().build()).compact();
        assertFailure(ErrorCode.INVALID_ACCESS_TOKEN, other);
    }

    @Test
    void rejectsMissingOrInvalidClaims() {
        Date future = new Date(System.currentTimeMillis() + 60000);
        assertFailure(ErrorCode.INVALID_ACCESS_TOKEN,
                Jwts.builder().subject("1").claim("sid", 2).signWith(key).compact());
        assertFailure(ErrorCode.INVALID_ACCESS_TOKEN,
                Jwts.builder().subject("1").expiration(future).signWith(key).compact());
        assertFailure(ErrorCode.INVALID_ACCESS_TOKEN,
                Jwts.builder().subject("x").claim("sid", 2).expiration(future).signWith(key).compact());
        assertFailure(ErrorCode.INVALID_ACCESS_TOKEN,
                Jwts.builder().subject("1").claim("sid", 1.5).expiration(future).signWith(key).compact());
    }
}
