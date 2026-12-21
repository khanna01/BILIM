package com.ssafy.bilim.global.mail;

// 받는 사람 한 명에게 보내는 메일. HTML을 못 여는 메일 앱을 위해 text도 함께 보낸다.
public record Mail(String to, String subject, String html, String text) {
    // 본문에 비밀번호 재설정 링크가 들어 있어 로그에 찍히지 않게 한다.
    @Override
    public String toString() {
        return "Mail[redacted]";
    }
}
