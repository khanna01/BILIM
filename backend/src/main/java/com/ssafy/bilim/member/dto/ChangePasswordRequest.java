package com.ssafy.bilim.member.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

// 새 비밀번호 규칙은 회원가입(SignupRequest)과 같다.
public record ChangePasswordRequest(
    @NotBlank(message = "현재 비밀번호를 입력해주세요.")
    String currentPassword,
    @NotBlank(message = "새 비밀번호를 입력해주세요.")
    @Size(min = 8, max = 20, message = "비밀번호는 8자 이상 20자 이하로 입력해주세요.")
    @Pattern(regexp = "[!-~]*", message = "비밀번호에는 영문, 숫자, 특수문자만 사용할 수 있습니다.")
    String newPassword
) {
    @Override
    public String toString() {
        return "ChangePasswordRequest[redacted]";
    }
}
