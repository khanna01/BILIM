package com.ssafy.bilim.member.dto;

import com.ssafy.bilim.member.domain.MemberRole;
import com.ssafy.bilim.member.domain.MemberStatus;

import java.time.LocalDateTime;
import java.util.List;

// 관리자용 회원 상세. 목록 항목에 상태 이력(최근 것부터)을 더한다.
public record AdminMemberDetailResponse(Long id, String email, String name, MemberRole role, MemberStatus status,
                                        LocalDateTime createdAt, LocalDateTime withdrawnAt,
                                        int unreturnedRentalCount, int overdueRentalCount,
                                        List<MemberStatusHistoryResponse> statusHistory) {

    public static AdminMemberDetailResponse of(AdminMemberResponse member, List<MemberStatusHistoryResponse> history) {
        return new AdminMemberDetailResponse(member.id(), member.email(), member.name(), member.role(),
                member.status(), member.createdAt(), member.withdrawnAt(), member.unreturnedRentalCount(),
                member.overdueRentalCount(), history);
    }
}
