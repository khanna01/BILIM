package com.ssafy.bilim.auth.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

// 로그인 성공 시 응답용 객체 - access token, refresh token 포함
@Getter
@AllArgsConstructor
public class LoginResponse {
    private String accessToken;
    private String refreshToken;
}
