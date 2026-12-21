package com.ssafy.bilim.auth.dto;

import com.ssafy.bilim.global.util.EmailNormalizer;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// 재설정 링크를 받을 이메일
public record PasswordResetMailRequest(
    @NotBlank(message = "이메일을 입력해주세요.")
    @Size(max = 254, message = "이메일은 254자 이하로 입력해주세요.")
    @Email(message = "올바른 이메일 형식이 아닙니다.")
    String email
) {
    public PasswordResetMailRequest {
        email = EmailNormalizer.normalize(email);
    }

    @Override
    public String toString() {
        return "PasswordResetMailRequest[redacted]";
    }
}
