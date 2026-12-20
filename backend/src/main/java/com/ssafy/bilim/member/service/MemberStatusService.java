package com.ssafy.bilim.member.service;

import com.ssafy.bilim.global.exception.BusinessException;
import com.ssafy.bilim.global.exception.ErrorCode;
import com.ssafy.bilim.member.domain.Member;
import com.ssafy.bilim.member.domain.MemberRole;
import com.ssafy.bilim.member.domain.MemberStatus;
import com.ssafy.bilim.member.dto.AdminMemberDetailResponse;
import com.ssafy.bilim.member.dto.ChangeMemberStatusRequest;
import com.ssafy.bilim.member.mapper.AdminMemberMapper;
import com.ssafy.bilim.member.mapper.MemberMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;

// 관리자의 회원 이용 정지와 해제. 정지는 새 대여만 막으므로 로그인 세션은 그대로 둔다.
@Service
@RequiredArgsConstructor
public class MemberStatusService {

    private final MemberMapper memberMapper;
    private final AdminMemberMapper adminMemberMapper;
    private final AdminMemberQueryService adminMemberQueryService;

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public AdminMemberDetailResponse changeStatus(Long memberId, ChangeMemberStatusRequest request, Long adminId) {
        MemberStatus to = request.status();

        // 탈퇴는 본인만 할 수 있다.
        if (to == MemberStatus.WITHDRAWN) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }

        // 1. 대여와 대기열 처리도 회원 행부터 잠그므로 여기서 순서가 정해진다. 정지가 먼저면 뒤의 대여는 거절된다.
        Member member = memberMapper.findByIdForUpdate(memberId);
        if (member == null) {
            throw new BusinessException(ErrorCode.MEMBER_NOT_FOUND);
        }

        // 2. 관리자 계정은 원래 대여할 수 없어 정지 대상이 아니다. 탈퇴 회원은 되돌릴 수 없고, 같은 상태로는 바꾸지 않는다.
        MemberStatus from = member.getStatus();
        if (member.getRole() != MemberRole.MEMBER || from == MemberStatus.WITHDRAWN || from == to) {
            throw new BusinessException(ErrorCode.MEMBER_STATUS_NOT_CHANGEABLE);
        }

        // 3. 상태 변경과 이력 기록. 대기열에 남은 접수는 작업자가 처리할 때 정지 여부를 다시 보고 실패시킨다.
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.MICROS);
        requireOne(adminMemberMapper.updateStatus(memberId, from, to));
        requireOne(adminMemberMapper.insertStatusHistory(memberId, from, to, request.reason(), adminId, now));

        return adminMemberQueryService.getMember(memberId);
    }

    private void requireOne(int affected) {
        if (affected != 1) {
            throw new IllegalStateException("회원 상태 변경에 실패했습니다.");
        }
    }
}
