package com.ssafy.bilim.member.util;

import java.util.Locale;

// 이메일 공백 처리 및 소문자 변환
public final class EmailNormalizer {

    private EmailNormalizer() {}

    public static String normalizer(String email) {
        if (email == null) return null;

        return email.trim().toLowerCase(Locale.ROOT);
    }
}
