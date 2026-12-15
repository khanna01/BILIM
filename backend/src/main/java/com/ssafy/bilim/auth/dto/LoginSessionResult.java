package com.ssafy.bilim.auth.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

// refresh token 원문과 세션 id 저장하기 위한 클래스
@Getter
@AllArgsConstructor
public class LoginSessionResult {
    // session id
    private final Long sessionId;
    // refresh token 원문
    private final String refreshToken;
}
