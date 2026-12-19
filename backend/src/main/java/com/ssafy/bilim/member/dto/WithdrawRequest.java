package com.ssafy.bilim.member.dto;

import jakarta.validation.constraints.NotBlank;

public record WithdrawRequest(
    @NotBlank(message = "현재 비밀번호를 입력해주세요.")
    String password
) {
    @Override
    public String toString() {
        return "WithdrawRequest[redacted]";
    }
}
