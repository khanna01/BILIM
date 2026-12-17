package com.ssafy.bilim.auth.dto;

import com.ssafy.bilim.global.util.EmailNormalizer;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record LoginRequest(
    @Email
    @NotBlank(message = "이메일을 입력해주세요.")
    String email,
    @NotBlank(message = "비밀번호를 입력해주세요.")
    String password
) {
    public LoginRequest {
        email = EmailNormalizer.normalize(email);
    }

    @Override
    public String toString() {
        return "LoginRequest[redacted]";
    }
}
