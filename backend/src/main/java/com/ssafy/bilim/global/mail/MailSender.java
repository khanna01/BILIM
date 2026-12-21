package com.ssafy.bilim.global.mail;

public interface MailSender {

    // API 키와 보내는 주소가 있는가. 없어도 서버는 켜지고 메일을 쓰는 기능만 꺼진다.
    boolean isConfigured();

    // 보내지 못하면 예외를 던진다. 외부 API를 기다리므로 DB 트랜잭션 안에서 부르지 않는다.
    void send(Mail mail);
}
