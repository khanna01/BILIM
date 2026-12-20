package com.ssafy.bilim.member.dto;

import com.ssafy.bilim.member.domain.MemberStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

// 이용 정지(SUSPENDED)·해제(ACTIVE) 요청. 사유는 관리자만 보는 상태 이력에 남는다.
public record ChangeMemberStatusRequest(
    @NotNull(message = "변경할 상태를 선택해주세요.")
    MemberStatus status,

    @NotBlank(message = "처리 사유를 입력해주세요.")
    @Size(max = 1000, message = "처리 사유는 1000자 이하로 입력해주세요.")
    String reason
) {
    public ChangeMemberStatusRequest {
        reason = reason == null ? null : reason.strip();
    }
}
