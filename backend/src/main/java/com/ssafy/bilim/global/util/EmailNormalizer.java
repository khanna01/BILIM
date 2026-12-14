package com.ssafy.bilim.global.util;

import java.util.Locale;

// 이메일 공백 처리 및 소문자 변환
public final class EmailNormalizer {

    private EmailNormalizer() {}

    public static String normalize(String email) {
        if (email == null) return null;

        return email.trim().toLowerCase(Locale.ROOT);
    }
}
