package com.ssafy.bilim.global.mail;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.BufferingClientHttpRequestFactory;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

// 메일 발송 서비스 Resend의 HTTP API로 보낸다. https://resend.com/docs/api-reference/emails/send-email
@Component
public class ResendMailSender implements MailSender {

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(10);

    private final RestClient restClient;
    private final String apiKey;
    private final String from;

    public ResendMailSender(@Value("${bilim.mail.base-url}") String baseUrl,
                            @Value("${bilim.mail.api-key}") String apiKey,
                            @Value("${bilim.mail.from}") String from) {
        HttpClient httpClient = HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(READ_TIMEOUT);

        // 본문 길이(Content-Length)를 함께 보내도록 다 만든 뒤에 전송한다. 길이 없는 요청을 거절하는 서버가 있다.
        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(new BufferingClientHttpRequestFactory(requestFactory))
                // 이 헤더가 없으면 Resend가 403으로 거절할 수 있다.
                .defaultHeader(HttpHeaders.USER_AGENT, "bilim-server")
                .build();
        this.apiKey = apiKey.strip();
        this.from = from.strip();
    }

    @Override
    public boolean isConfigured() {
        return !apiKey.isBlank() && !from.isBlank();
    }

    @Override
    public void send(Mail mail) {
        try {
            restClient.post()
                    .uri("/emails")
                    .headers(headers -> headers.setBearerAuth(apiKey))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of(
                            "from", "빌림 <" + from + ">",
                            "to", List.of(mail.to()),
                            "subject", mail.subject(),
                            "html", mail.html(),
                            "text", mail.text()))
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientResponseException e) {
            // 오류 본문과 원래 예외에는 키나 메일 내용이 섞일 수 있어 상태 코드만 남긴다.
            throw new IllegalStateException("메일 발송 실패: HTTP " + e.getStatusCode().value());
        } catch (RuntimeException e) {
            throw new IllegalStateException("메일 발송 실패: "
                    + NestedExceptionUtils.getMostSpecificCause(e).getClass().getSimpleName());
        }
    }
}
