package com.ssafy.bilim.auth.dto;

// 구글 버튼을 그릴 때 쓰는 앱 ID. 비밀값이 아니다. 설정이 없으면 null이고 화면은 버튼을 숨긴다.
public record GoogleClientIdResponse(String clientId) {}
