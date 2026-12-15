package com.ssafy.bilim.auth.service;

import com.ssafy.bilim.global.exception.BusinessException;
import com.ssafy.bilim.global.exception.ErrorCode;
import com.ssafy.bilim.global.security.AuthenticatedMember;
import com.ssafy.bilim.global.security.JwtTokenProvider;
import com.ssafy.bilim.member.domain.Member;
import com.ssafy.bilim.member.domain.MemberStatus;
import com.ssafy.bilim.member.mapper.MemberMapper;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AuthenticationService {

    private final LoginSessionService loginSessionService;
    private final JwtTokenProvider jwtTokenProvider;
    private final MemberMapper memberMapper;

    public AuthenticatedMember authenticate(String accessToken) {
        if (accessToken == null || accessToken.isBlank()) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }

        // 토큰 해석 오류만 인증 실패로 변환하고 DB 오류는 그대로 전파
        long memberId;
        Long sessionId;
        try {
            // 사용자 정보 받아오기
            Claims claims = jwtTokenProvider.getClaims(accessToken);
            memberId = Long.parseLong(claims.getSubject());
            sessionId = claims.get("sid", Long.class);
            if (claims.getExpiration() == null || memberId <= 0 || sessionId == null || sessionId <= 0) {
                throw new BusinessException(ErrorCode.INVALID_ACCESS_TOKEN);
            }
        } catch (ExpiredJwtException e) {
            throw new BusinessException(ErrorCode.EXPIRED_ACCESS_TOKEN);
        } catch (JwtException | IllegalArgumentException e) {
            throw new BusinessException(ErrorCode.INVALID_ACCESS_TOKEN);
        }

        loginSessionService.getValidSession(sessionId, memberId);
        Member member = memberMapper.findById(memberId);
        // 사용자가 없거나 탈퇴회원이라면
        if (member == null || member.getStatus() == MemberStatus.WITHDRAWN) {
            throw new BusinessException(ErrorCode.INVALID_SESSION);
        }

        // 인증된 사용자 객체로 만들어 반환
        return new AuthenticatedMember(memberId, sessionId, member.getRole());
    }
}
