package com.ssafy.bilim.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// 구글 버튼이 화면에 준 ID 토큰(credential)
public record GoogleCredentialRequest(
    @NotBlank(message = "구글 계정으로 다시 시도해주세요.")
    @Size(max = 8192, message = "구글 계정으로 다시 시도해주세요.")
    String credential
) {
    @Override
    public String toString() {
        return "GoogleCredentialRequest[redacted]";
    }
}
