package com.ssafy.bilim.auth.service;

import com.ssafy.bilim.auth.domain.LoginSession;
import com.ssafy.bilim.auth.dto.LoginSessionResult;
import com.ssafy.bilim.auth.dto.TokenRefreshResponse;
import com.ssafy.bilim.auth.mapper.LoginSessionMapper;
import com.ssafy.bilim.auth.util.RefreshTokenGenerator;
import com.ssafy.bilim.global.exception.BusinessException;
import com.ssafy.bilim.global.exception.ErrorCode;
import com.ssafy.bilim.member.domain.Member;
import com.ssafy.bilim.member.domain.MemberStatus;
import com.ssafy.bilim.member.mapper.MemberMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

// 로그인 세션 관리 클래스 - 로그인 세션 생성 / 세션 유효성 검증 / 토큰 교체 / 세션 폐기
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class LoginSessionService {

    private final LoginSessionMapper loginSessionMapper;
    private final MemberMapper memberMapper;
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
        return new LoginSessionResult(loginSession.getId(), refreshToken, memberId);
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
    @Transactional
    public LoginSessionResult rotateRefreshToken(String refreshToken) {

        // 1. 전달받은 Refresh Token 해시 계산
        byte[] tokenHash = refreshTokenGenerator.hashRefreshToken(refreshToken);

        // 2. 해시값으로 세션 ID와 회원 ID 조회
        LoginSession loginSession = loginSessionMapper.findByTokenHash(tokenHash);

        // 3. 조회 결과가 없다면 예외 발생
        if (loginSession == null) {
            throw new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN);
        }

        // 4. 회원 ID로 회원 잠금 조회
        Member member = memberMapper.findByIdForUpdate(loginSession.getMemberId());

        // 5. 회원 존재 여부 및 탈퇴 상태 확인
        if (member == null || member.getStatus() == MemberStatus.WITHDRAWN) {
            throw new BusinessException(ErrorCode.INVALID_SESSION);
        }

        // 6. 회원 ID와 세션 ID로 로그인 세션 잠금 조회
        LoginSession lockedSession = loginSessionMapper.findByIdAndMemberIdForUpdate(loginSession.getId(), member.getId());

        // 7. 세션 존재 여부, 만료 및 폐기 확인
        if (!validateSession(lockedSession)) {
            throw new BusinessException(ErrorCode.INVALID_SESSION);
        }

        // 8. 현재 저장된 해시와 요청 토큰 해시 재검증
        if (!MessageDigest.isEqual(tokenHash, lockedSession.getTokenHash())) {
            throw new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN);
        }
        // 9. 새로운 Refresh Token 원문 생성
        String newToken = refreshTokenGenerator.createRefreshToken();

        // 10. 새로운 Refresh Token 해시 계산
        byte[] newTokenHash = refreshTokenGenerator.hashRefreshToken(newToken);

        // 11. 기존 세션의 토큰 해시 UPDATE
        int result = loginSessionMapper.updateTokenHash(tokenHash, newTokenHash);

        // 12. UPDATE 결과 확인
        if (result != 1) {
            throw new BusinessException(ErrorCode.INVALID_SESSION);
        }

        // 13. 회원 ID, 세션 ID, 새로운 Refresh Token 원문 반환
        return new LoginSessionResult(loginSession.getId(), newToken, member.getId());
    }

    // 특정 세션 폐기
    @Transactional
    public void revokeSession(Long memberId, Long sessionId) {
        Member member = memberMapper.findByIdForUpdate(memberId);
        if (member == null) {
            throw new BusinessException(ErrorCode.INVALID_SESSION);
        }
        int result = loginSessionMapper.revokeSession(memberId, sessionId);
        if (result != 1) {
            throw new BusinessException(ErrorCode.INVALID_SESSION);
        }
    }

    // 전체 세션 페기
    @Transactional
    public void revokeAllSessions(Long memberId) {
        Member member = memberMapper.findByIdForUpdate(memberId);

        loginSessionMapper.revokeAllSessions(memberId);
    }
}
