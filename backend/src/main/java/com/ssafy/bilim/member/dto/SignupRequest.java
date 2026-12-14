package com.ssafy.bilim.member.dto;

import com.ssafy.bilim.global.util.EmailNormalizer;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;

// 회원가입 시 사용자에게 받는 데이터 -> 이메일, 이름, 비밀번호
@Getter
@NoArgsConstructor
public class SignupRequest {

    @NotBlank(message = "이름을 입력해주세요.")
    @Size(max = 100, message = "이름은 100자 이하로 입력해주세요.")
    private String name;

    @NotBlank(message = "이메일을 입력해주세요.")
    @Size(max = 254, message = "이메일은 254자 이하로 입력해주세요.")
    @Email(message = "올바른 이메일 형식이 아닙니다.")
    private String email;

    @NotBlank(message = "비밀번호를 입력해주세요.")
    @Size(min = 8, max = 20, message = "비밀번호는 8자 이상 20자 이하로 입력해주세요.")
    @Pattern(regexp = "[!-~]*", message = "비밀번호에는 영문, 숫자, 특수문자만 사용할 수 있습니다.")
    private String password;

    // 이메일 정규화
    public void setEmail(String email) {
        this.email = EmailNormalizer.normalize(email);
    }
}
