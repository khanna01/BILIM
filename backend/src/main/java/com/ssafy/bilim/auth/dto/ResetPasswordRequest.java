package com.ssafy.bilim.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

// 메일로 받은 토큰과 새 비밀번호. 비밀번호 규칙은 회원가입(SignupRequest)과 같다.
public record ResetPasswordRequest(
    @NotBlank(message = "재설정 링크를 다시 확인해주세요.")
    @Size(max = 100, message = "재설정 링크를 다시 확인해주세요.")
    String token,
    @NotBlank(message = "새 비밀번호를 입력해주세요.")
    @Size(min = 8, max = 20, message = "비밀번호는 8자 이상 20자 이하로 입력해주세요.")
    @Pattern(regexp = "[!-~]*", message = "비밀번호에는 영문, 숫자, 특수문자만 사용할 수 있습니다.")
    String newPassword
) {
    @Override
    public String toString() {
        return "ResetPasswordRequest[redacted]";
    }
}
