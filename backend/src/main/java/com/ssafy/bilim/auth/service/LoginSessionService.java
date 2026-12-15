package com.ssafy.bilim.auth.service;

import com.ssafy.bilim.auth.domain.LoginSession;
import com.ssafy.bilim.auth.dto.LoginSessionResult;
import com.ssafy.bilim.auth.mapper.LoginSessionMapper;
import com.ssafy.bilim.auth.util.RefreshTokenGenerator;
import com.ssafy.bilim.global.exception.BusinessException;
import com.ssafy.bilim.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;

// 로그인 세션 관리 클래스 - 로그인 세션 생성 / 세션 유효성 검증 / 토큰 교체 / 세션 폐기
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class LoginSessionService {

    private final LoginSessionMapper loginSessionMapper;
    private final RefreshTokenGenerator refreshTokenGenerator;
    @Value("${bilim.jwt.refresh-expmin}")
    private long refreshExpireTime;

    // 로그인 세션 생성
    // 생성하고서 DB에 저장, 로그인 응답 반환
    @Transactional
    public LoginSessionResult createSession(Long memberId) {
        // memberID, refresh token, 만료 시간 설정해주기

        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        LocalDateTime expiresAt = now.plusMinutes(refreshExpireTime);

        // refresh token 생성 (원문)
        String refreshToken = refreshTokenGenerator.createRefreshToken();
        byte[] tokenHash = refreshTokenGenerator.hashRefreshToken(refreshToken);
        LoginSession loginSession = new LoginSession(memberId, tokenHash, expiresAt);
        int result = loginSessionMapper.insert(loginSession);
        // 로그인 실패나 id 가져오지 못하면 예외 발생
        if (result != 1 || loginSession.getId() == null) {
            throw new IllegalStateException("로그인에 실패했습니다.");
        }
        // 세션 id와 토큰 원문을 가지도록
        return new LoginSessionResult(loginSession.getId(), refreshToken);
    }

    // 세션 유효성 검증
    // 검증 항목 - 세션 존재하나 / 해당 회원의 세션인가 / 만료되지 않았나 / 폐기되지 않았나
    public boolean validateSession(LoginSession loginSession) {
        if (loginSession == null) {
            return false;
        }

        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);

        if (loginSession.isExpired(now) || loginSession.isRevoked()) {
            return false;
        }
        return true;
    }

    public LoginSession getValidSession(Long sessionId, Long memberId) {
        // DB에서 로그인 세션 조회
        LoginSession loginSession = loginSessionMapper.findByIdAndMemberId(sessionId, memberId);
        // 유효성 검사
        if (!this.validateSession(loginSession)) {
            throw new BusinessException(ErrorCode.INVALID_SESSION);
        }

        // 유효하면 세션 반환
        return loginSession;
    }

    // 토큰 교체
    public void rotateRefreshToken(LoginSession loginSession) {

    }

    // 특정 세션 폐기
    public void revokeSession() {

    }

    // 전체 세션 페기
    public void revokeAllSessions() {
    }
}
