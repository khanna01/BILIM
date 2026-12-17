package com.ssafy.bilim.item.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;

// 물품 폐기 요청 (사유는 상태 이력에 남음)
@Getter
@NoArgsConstructor
public class DisposeItemRequest {

    @NotBlank(message = "폐기 사유를 입력해주세요.")
    @Size(max = 1000, message = "폐기 사유는 1000자 이하로 입력해주세요.")
    private String reason;

    // 사유 정규화: 앞뒤 공백 제거
    public void setReason(String reason) {
        this.reason = reason == null ? null : reason.trim();
    }
}
