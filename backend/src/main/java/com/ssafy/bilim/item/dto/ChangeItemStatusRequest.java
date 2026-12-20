package com.ssafy.bilim.item.dto;

import com.ssafy.bilim.item.domain.ItemStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;

// 수리·분실 상태 변경 요청 (사유는 상태 이력에 남음)
@Getter
@NoArgsConstructor
public class ChangeItemStatusRequest {

    @NotNull(message = "변경할 상태를 선택해주세요.")
    private ItemStatus status;

    // 관리자가 화면에서 본 미종료 대여 (대여 중 분실·되찾음일 때만 보냄)
    private Long rentalId;

    @NotBlank(message = "변경 사유를 입력해주세요.")
    @Size(max = 1000, message = "변경 사유는 1000자 이하로 입력해주세요.")
    private String reason;

    // 사유 정규화: 앞뒤 공백 제거
    public void setReason(String reason) {
        this.reason = reason == null ? null : reason.trim();
    }
}
