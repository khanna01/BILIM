package com.ssafy.bilim.global.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jws;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import io.jsonwebtoken.JwtParser;

import javax.crypto.SecretKey;
import java.util.Date;

@Component
@Slf4j
public class JwtTokenProvider {
    private final long accessTokenExpmin;
    private final SecretKey secretKey;
    private final JwtParser jwtParser;

    public JwtTokenProvider(@Value("${bilim.jwt.access-expmin}") long accessTokenExpmin,
                            @Value("${bilim.jwt.secret-string}") String secretKey) {
        this.accessTokenExpmin = accessTokenExpmin;
        this.secretKey = Keys.hmacShaKeyFor(Decoders.BASE64.decode(secretKey));
        // jwt parser 초기화 - jwt 분석 및 검증할 객체 생성, jwt 검증시 사용할 secretKey 서명키 사용
        jwtParser = Jwts.parser().verifyWith(this.secretKey).build();
    }

    // access token 생성
    // payload에 들어갈 내용 : sub - 회원 id / sid - 로그인 세션 id / iat - 발급 시간 / exp - 만료 시간
    public String createAccessToken(Long memberId, Long sessionId) {
        // 만료 시간은 발급 시간 + 설정 시간
        Date expireDate = new Date(System.currentTimeMillis() + 1000 * 60 * accessTokenExpmin);

        return Jwts.builder().subject(String.valueOf(memberId))  // 토큰 제목 설정 - sub
                .claim("sid", sessionId) // sid 설정
                .issuedAt(new Date(System.currentTimeMillis())) // 발급 시간 설정 - iat
                .expiration(expireDate)  // 만료 시간 설정
                .signWith(this.secretKey)  // 서명 알고리즘 설정
                .compact();  // JWT 문자열로 반환(직렬화 처리)
    }

    // 토큰 검증 및 claim 정보 반환
    public Claims getClaims(String token) {
        // 검증 성공 시 Jws<Claims> 반환
        // 검증 실패 시 예외 발생
        Jws<Claims> jws = jwtParser.parseSignedClaims(token);

        // 검증 실패 시 반환되지 않음
        return jws.getPayload();
    }
}
