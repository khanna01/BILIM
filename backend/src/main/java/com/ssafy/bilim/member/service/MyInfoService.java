package com.ssafy.bilim.member.service;

import com.ssafy.bilim.auth.mapper.PasswordResetTokenMapper;
import com.ssafy.bilim.auth.service.LoginSessionService;
import com.ssafy.bilim.global.exception.BusinessException;
import com.ssafy.bilim.global.exception.ErrorCode;
import com.ssafy.bilim.member.domain.Member;
import com.ssafy.bilim.member.domain.MemberStatus;
import com.ssafy.bilim.member.dto.ChangePasswordRequest;
import com.ssafy.bilim.member.dto.MyInfoResponse;
import com.ssafy.bilim.member.dto.UpdateMyInfoRequest;
import com.ssafy.bilim.member.mapper.MemberMapper;
import com.ssafy.bilim.rental.mapper.RentalMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;

// 로그인한 회원 본인의 정보 조회, 이름 수정, 비밀번호 변경
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MyInfoService {

    private final MemberMapper memberMapper;
    private final RentalMapper rentalMapper;
    private final PasswordEncoder passwordEncoder;
    private final LoginSessionService loginSessionService;
    private final PasswordResetTokenMapper passwordResetTokenMapper;

    public MyInfoResponse getMyInfo(Long memberId) {
        Member member = memberMapper.findProfileById(memberId);
        requireActiveAccount(member);

        // 새 대여를 막을 때와 같은 쿼리로 판정해 화면 안내와 실제 제한이 어긋나지 않게 한다.
        boolean overdue = rentalMapper.existsOverdueRental(memberId, LocalDateTime.now(ZoneOffset.UTC)) > 0;
        return MyInfoResponse.of(member, overdue, memberMapper.hasPassword(memberId));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public MyInfoResponse updateMyInfo(Long memberId, UpdateMyInfoRequest request) {
        requireActiveAccount(memberMapper.findByIdForUpdate(memberId));
        requireOne(memberMapper.updateName(memberId, request.name()));
        return getMyInfo(memberId);
    }

    // 비밀번호 변경과 세션 폐기는 한 트랜잭션이다. 하나라도 실패하면 모두 되돌린다.
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void changePassword(Long memberId, ChangePasswordRequest request) {
        // 느린 해시 계산은 회원 행을 잠그기 전에 끝낸다.
        String newPasswordHash = passwordEncoder.encode(request.newPassword());

        // 동시에 온 로그인·변경·토큰 갱신·탈퇴와 순서를 정하려고 회원 행부터 잠근 뒤 검증한다.
        requireActiveAccount(memberMapper.findByIdForUpdate(memberId));

        if (!passwordEncoder.matches(request.currentPassword(), memberMapper.findPasswordHashByIdForUpdate(memberId))) {
            throw new BusinessException(ErrorCode.PASSWORD_MISMATCH);
        }

        requireOne(memberMapper.updatePasswordHash(memberId, newPasswordHash));
        // 전에 받아 둔 재설정 링크로 비밀번호가 다시 바뀌지 않게 한다.
        passwordResetTokenMapper.invalidateAll(memberId);
        loginSessionService.revokeAllSessions(memberId);
    }

    private void requireActiveAccount(Member member) {
        if (member == null || member.getStatus() == MemberStatus.WITHDRAWN) {
            throw new BusinessException(ErrorCode.INVALID_SESSION);
        }
    }

    private void requireOne(int affected) {
        if (affected != 1) {
            throw new IllegalStateException("회원 정보 변경에 실패했습니다.");
        }
    }
}
