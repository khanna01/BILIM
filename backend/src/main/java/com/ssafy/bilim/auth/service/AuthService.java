package com.ssafy.bilim.auth.service;

import com.ssafy.bilim.auth.dto.LoginRequest;
import com.ssafy.bilim.auth.dto.LoginResponse;
import com.ssafy.bilim.auth.dto.LoginSessionResult;
import com.ssafy.bilim.auth.dto.TokenRefreshRequest;
import com.ssafy.bilim.auth.dto.TokenRefreshResponse;
import com.ssafy.bilim.global.exception.BusinessException;
import com.ssafy.bilim.global.exception.ErrorCode;
import com.ssafy.bilim.global.security.JwtTokenProvider;
import com.ssafy.bilim.member.domain.Member;
import com.ssafy.bilim.member.domain.MemberStatus;
import com.ssafy.bilim.member.mapper.MemberMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// 로그인, 토큰 갱신, 로그아웃 서비스
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AuthService {

    private final MemberMapper memberMapper;
    private final PasswordEncoder passwordEncoder;
    private final LoginSessionService loginSessionService;
    private final JwtTokenProvider jwtTokenProvider;

    // 로그인 처리
    @Transactional
    public LoginResponse login(LoginRequest request) {
        // 회원 정보 가져오기
        Member member = memberMapper.findByEmail(request.email());
        // 회원이 존재하지 않으면
        if (member == null) {
            throw new BusinessException(ErrorCode.INVALID_CREDENTIALS);
        }
        // 탈퇴 회원이라면
        if (member.getStatus() == MemberStatus.WITHDRAWN) {
            throw new BusinessException(ErrorCode.INVALID_CREDENTIALS);
        }
        // 비밀번호가 일치하는지 - matches로
        if (!passwordEncoder.matches(request.password(), member.getPasswordHash())) {
            throw new BusinessException(ErrorCode.INVALID_CREDENTIALS);
        }
        // 대조하는 사이 비밀번호가 바뀌었으면 거절한다. 그대로 두면 새 세션이 전체 세션 폐기를 피해 남는다.
        if (!member.getPasswordHash().equals(memberMapper.findPasswordHashByIdForUpdate(member.getId()))) {
            throw new BusinessException(ErrorCode.INVALID_CREDENTIALS);
        }

        LoginSessionResult loginSessionResult = loginSessionService.createSession(member.getId());
        // access token 생성하고 응답으로 반환 - 생성위해 member id, session id 넘기기
        String accessToken = jwtTokenProvider.createAccessToken(member.getId(), loginSessionResult.sessionId());
        // 로그인 성공 응답으로 access token, refresh token 원문 응답
        return new LoginResponse(accessToken, loginSessionResult.refreshToken());
    }

    @Transactional
    public TokenRefreshResponse refresh(TokenRefreshRequest request) {
        // refresh token 변경
        LoginSessionResult result = loginSessionService.rotateRefreshToken(request.refreshToken());

        // 새로운 access token 발급
        String accessToken = jwtTokenProvider.createAccessToken(result.memberId(), result.sessionId());

        // access token, refresh token 원문 반환
        return new TokenRefreshResponse(accessToken, result.refreshToken());
    }

    @Transactional
    public void logout(Long memberId, Long sessionId) {
        loginSessionService.revokeSession(memberId, sessionId);
    }
}
