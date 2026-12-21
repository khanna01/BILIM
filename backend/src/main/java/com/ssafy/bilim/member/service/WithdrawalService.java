package com.ssafy.bilim.member.service;

import com.ssafy.bilim.auth.mapper.OauthIdentityMapper;
import com.ssafy.bilim.auth.service.GoogleAccountService;
import com.ssafy.bilim.auth.service.LoginSessionService;
import com.ssafy.bilim.global.exception.BusinessException;
import com.ssafy.bilim.global.exception.ErrorCode;
import com.ssafy.bilim.item.mapper.ItemMapper;
import com.ssafy.bilim.member.domain.Member;
import com.ssafy.bilim.member.domain.MemberRole;
import com.ssafy.bilim.member.domain.MemberStatus;
import com.ssafy.bilim.member.dto.WithdrawRequest;
import com.ssafy.bilim.member.mapper.MemberMapper;
import com.ssafy.bilim.member.mapper.WithdrawalMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.function.BooleanSupplier;

@Service
@RequiredArgsConstructor
public class WithdrawalService {

    private static final String HISTORY_REASON = "본인 탈퇴";
    private static final String QUEUE_RESULT_CODE = "MEMBER_WITHDRAWN";

    private final MemberMapper memberMapper;
    private final WithdrawalMapper withdrawalMapper;
    private final ItemMapper itemMapper;
    private final OauthIdentityMapper oauthIdentityMapper;
    private final PasswordEncoder passwordEncoder;
    private final LoginSessionService loginSessionService;
    private final ProfileImageService profileImageService;

    // 회원과 대여·반납 이력은 지우지 않고 상태만 바꾼다.
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void withdraw(Long memberId, WithdrawRequest request) {
        withdraw(memberId, ErrorCode.PASSWORD_MISMATCH, () ->
                passwordEncoder.matches(request.password(), memberMapper.findPasswordHashByIdForUpdate(memberId)));
    }

    // 비밀번호 대신 구글로 다시 확인한 경우. googleSubject는 방금 검증한 구글 계정 번호이다.
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void withdrawWithGoogle(Long memberId, String googleSubject) {
        withdraw(memberId, ErrorCode.GOOGLE_ACCOUNT_MISMATCH, () ->
                memberId.equals(oauthIdentityMapper.findMemberId(GoogleAccountService.PROVIDER, googleSubject)));
    }

    private void withdraw(Long memberId, ErrorCode notOwner, BooleanSupplier isOwner) {
        // 1. 대여·반납·비밀번호 변경도 회원 행부터 잠그므로 여기서 순서가 정해진다. 검증은 모두 잠근 뒤에 한다.
        Member member = memberMapper.findByIdForUpdate(memberId);
        if (member == null || member.getStatus() == MemberStatus.WITHDRAWN) {
            throw new BusinessException(ErrorCode.INVALID_SESSION);
        }

        // 2. 관리자는 하나뿐이라 탈퇴하면 반납을 확인할 사람이 없어진다.
        if (member.getRole() != MemberRole.MEMBER) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }

        // 3. 본인 확인
        if (!isOwner.getAsBoolean()) {
            throw new BusinessException(notOwner);
        }

        // 4. 미종료 대여 확인
        if (withdrawalMapper.existsUnreturnedRental(memberId)) {
            throw new BusinessException(ErrorCode.UNRETURNED_RENTAL_EXISTS);
        }

        // 5. 상태 변경과 이력 기록
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.MICROS);
        requireOne(withdrawalMapper.withdraw(memberId, now));
        // 사진 이름은 위 쿼리가 함께 비운다. 파일은 탈퇴가 확정된 뒤에 지운다.
        profileImageService.deleteFileAfterCommit(member.getProfileImageKey());
        requireOne(withdrawalMapper.insertHistory(memberId, member.getStatus(), HISTORY_REASON, now));

        // 6. 로그인 세션, 비밀번호 재설정 토큰, 대기열 요청 무효화. 없을 수 있어 건수는 확인하지 않는다.
        loginSessionService.revokeAllSessions(memberId);
        withdrawalMapper.invalidateResetTokens(memberId, now);
        // 대기열 행을 바꾸면 DB가 외래 키를 확인하려고 물품 행도 잠근다. 대기열 작업자(물품 → 대기열)와
        // 순서가 엇갈려 교착이 나지 않도록 물품부터 잠근다.
        withdrawalMapper.findWaitingItemIds(memberId).forEach(itemMapper::findByIdForUpdate);
        withdrawalMapper.failWaitingQueue(memberId, QUEUE_RESULT_CODE, now);
    }

    private void requireOne(int affected) {
        if (affected != 1) {
            throw new IllegalStateException("회원 탈퇴 처리에 실패했습니다.");
        }
    }
}
