package com.ssafy.bilim.auth.service;

import com.ssafy.bilim.auth.dto.GoogleAccount;
import com.ssafy.bilim.global.exception.BusinessException;
import com.ssafy.bilim.global.exception.ErrorCode;
import com.ssafy.bilim.global.util.EmailNormalizer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;
import java.util.List;
import java.util.Set;

// 구글이 화면에 준 ID 토큰이 진짜인지 확인한다.
// https://developers.google.com/identity/gsi/web/guides/verify-google-id-token
@Slf4j
@Component
public class GoogleTokenVerifier {

    private static final Set<String> ISSUERS = Set.of("accounts.google.com", "https://accounts.google.com");
    private static final int EMAIL_MAX_LENGTH = 254;

    private final String clientId;
    private final JwtDecoder jwtDecoder;

    public GoogleTokenVerifier(@Value("${bilim.google.client-id}") String clientId,
                               @Value("${bilim.google.jwk-set-uri}") String jwkSetUri) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(3));
        requestFactory.setReadTimeout(Duration.ofSeconds(5));

        // 서명(RS256)은 구글 공개 키로 확인한다. 공개 키를 받아 두고 바뀌면 다시 받는 일은 NimbusJwtDecoder가 한다.
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(jwkSetUri)
                .restOperations(new RestTemplate(requestFactory))
                .build();
        decoder.setJwtValidator(new JwtTimestampValidator()); // 만료 시각. 시계 오차는 60초까지 봐준다.

        this.clientId = clientId.strip();
        this.jwtDecoder = decoder;
    }

    // 설정하지 않았으면 null
    public String getClientId() {
        return clientId.isBlank() ? null : clientId;
    }

    public GoogleAccount verify(String credential) {
        if (getClientId() == null) {
            throw new BusinessException(ErrorCode.GOOGLE_NOT_CONFIGURED);
        }

        Jwt token;
        try {
            token = jwtDecoder.decode(credential);
        } catch (BadJwtException e) {
            throw new BusinessException(ErrorCode.INVALID_GOOGLE_TOKEN);
        } catch (JwtException e) {
            // 토큰 문제가 아니라 구글 공개 키를 받지 못한 것이다.
            log.warn("구글 공개 키를 받지 못함: {}", e.getClass().getSimpleName());
            throw new BusinessException(ErrorCode.GOOGLE_UNAVAILABLE);
        }

        // aud: 다른 앱이 받은 토큰을 가져와 쓰지 못하게 한다. email_verified: 이메일 주인인지 구글이 확인했다.
        String email = EmailNormalizer.normalize(token.getClaimAsString("email"));
        boolean valid = token.getExpiresAt() != null
                && ISSUERS.contains(String.valueOf(token.getClaimAsString("iss")))
                && List.of(clientId).equals(token.getAudience())
                && token.getSubject() != null && !token.getSubject().isBlank()
                && Boolean.TRUE.equals(token.getClaimAsBoolean("email_verified"))
                && email != null && email.contains("@") && email.length() <= EMAIL_MAX_LENGTH;
        if (!valid) {
            throw new BusinessException(ErrorCode.INVALID_GOOGLE_TOKEN);
        }
        return new GoogleAccount(token.getSubject(), email, token.getClaimAsString("name"));
    }
}
