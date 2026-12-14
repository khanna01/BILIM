package com.ssafy.bilim.auth.dto;

import com.ssafy.bilim.member.util.EmailNormalizer;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;

// 로그인 요청 시 전달할 데이터 - 이메일, 비밀번호
@Getter
public class LoginRequest {
    @Email
    @NotBlank(message = "이메일을 입력해주세요.")
    private String email;

    @NotBlank(message = "비밀번호를 입력해주세요.")
    private String password;

    // 이메일 정규화
    public void setEmail(String email) {
        this.email = EmailNormalizer.normalizer(email);
    }
}
