package com.ssafy.bilim.member.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

// 회원가입 성공 시 화면에 넘겨줄 데이터 - id, 이메일, 이름
@Getter
@AllArgsConstructor
public class SignupResponse {
    private final Long id;
    private final String name;
    private final String email;
}
