package com.ssafy.bilim.member.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// 회원이 직접 고칠 수 있는 항목만 받는다. 이메일은 로그인 식별자라 수정할 수 없다.
public record UpdateMyInfoRequest(
    @NotBlank(message = "이름을 입력해주세요.")
    @Size(max = 100, message = "이름은 100자 이하로 입력해주세요.")
    String name
) {}
