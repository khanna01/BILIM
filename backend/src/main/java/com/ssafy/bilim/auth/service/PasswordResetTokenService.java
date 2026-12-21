package com.ssafy.bilim.auth.service;

import com.ssafy.bilim.auth.mapper.PasswordResetTokenMapper;
import com.ssafy.bilim.auth.util.RefreshTokenGenerator;
import com.ssafy.bilim.global.exception.BusinessException;
import com.ssafy.bilim.global.exception.ErrorCode;
import com.ssafy.bilim.member.domain.Member;
import com.ssafy.bilim.member.domain.MemberStatus;
import com.ssafy.bilim.member.mapper.MemberMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;

// 비밀번호 재설정 토큰의 발급과 사용. DB만 다루고 메일은 PasswordResetService가 보낸다.
@Service
@RequiredArgsConstructor
public class PasswordResetTokenService {

    static final Duration VALID_TIME = Duration.ofMinutes(30);
    static final Duration MEMBER_INTERVAL = Duration.ofMinutes(1);
    static final int MEMBER_DAILY_LIMIT = 5;
    // Resend 무료 한도(하루 100통)보다 낮게 둔다. 동시에 온 요청이 몇 통 넘겨도 한도 안에 든다.
    static final int TOTAL_DAILY_LIMIT = 80;

    private final PasswordResetTokenMapper tokenMapper;
    private final MemberMapper memberMapper;
    private final RefreshTokenGenerator tokenGenerator;
    private final PasswordEncoder passwordEncoder;
    private final LoginSessionService loginSessionService;

    @Transactional(readOnly = true)
    public boolean isDailyLimitReached() {
        return tokenMapper.countIssuedSince(null, startOfToday(now())) >= TOTAL_DAILY_LIMIT;
    }

    // 메일에 넣을 토큰 원문을 돌려준다. 보내면 안 되는 경우는 null이다. DB에는 해시만 남는다.
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public String issue(String email) {
        Member found = memberMapper.findByEmail(email);
        if (found == null) {
            return null;
        }

        // 회원 행을 잠가, 같은 회원의 요청이 동시에 와도 간격과 횟수를 차례로 확인한다.
        Member member = memberMapper.findByIdForUpdate(found.getId());
        // 이용 정지 회원은 로그인할 수 있으므로 비밀번호도 찾을 수 있다.
        if (member == null || member.getStatus() == MemberStatus.WITHDRAWN) {
            return null;
        }

        LocalDateTime now = now();
        LocalDateTime today = startOfToday(now);
        if (tokenMapper.countIssuedSince(member.getId(), now.minus(MEMBER_INTERVAL)) > 0
                || tokenMapper.countIssuedSince(member.getId(), today) >= MEMBER_DAILY_LIMIT
                || tokenMapper.countIssuedSince(null, today) >= TOTAL_DAILY_LIMIT) {
            return null;
        }

        // 앞서 보낸 링크는 끊지 않는다. 끊으면 남이 요청을 반복해 본인이 링크를 못 쓰게 할 수 있다.
        String token = tokenGenerator.createRefreshToken();
        requireOne(tokenMapper.insert(member.getId(), tokenGenerator.hashRefreshToken(token),
                now, now.plus(VALID_TIME)));
        return token;
    }

    // 비밀번호 저장, 토큰 사용, 남은 토큰 무효화, 모든 세션 폐기는 한 트랜잭션이다. 하나라도 실패하면 모두 되돌린다.
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void resetPassword(String token, String newPassword) {
        byte[] tokenHash = tokenGenerator.hashRefreshToken(token);

        // 1. 엉터리 토큰은 느린 해시 계산을 하기 전에 거절한다.
        Long memberId = tokenMapper.findMemberIdByUsableToken(tokenHash);
        if (memberId == null) {
            throw new BusinessException(ErrorCode.INVALID_RESET_TOKEN);
        }
        String newPasswordHash = passwordEncoder.encode(newPassword);

        // 2. 로그인·비밀번호 변경·탈퇴와 순서를 정하려고 회원 행부터 잠근다.
        Member member = memberMapper.findByIdForUpdate(memberId);
        if (member == null || member.getStatus() == MemberStatus.WITHDRAWN) {
            throw new BusinessException(ErrorCode.INVALID_RESET_TOKEN);
        }

        // 3. 잠금을 기다리는 사이 다른 요청이 먼저 썼으면 0건이라 거절된다.
        if (tokenMapper.consume(tokenHash) != 1) {
            throw new BusinessException(ErrorCode.INVALID_RESET_TOKEN);
        }

        // 4. 저장하고, 남은 링크와 로그인을 모두 끊는다.
        requireOne(memberMapper.updatePasswordHash(memberId, newPasswordHash));
        tokenMapper.invalidateAll(memberId);
        loginSessionService.revokeAllSessions(memberId);
    }

    private LocalDateTime now() {
        return LocalDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.MICROS);
    }

    // Resend의 하루 한도가 UTC 자정(한국 시간 오전 9시)에 새로 시작하므로 같은 기준으로 센다.
    private LocalDateTime startOfToday(LocalDateTime now) {
        return now.truncatedTo(ChronoUnit.DAYS);
    }

    private void requireOne(int affected) {
        if (affected != 1) {
            throw new IllegalStateException("비밀번호 재설정에 실패했습니다.");
        }
    }
}
