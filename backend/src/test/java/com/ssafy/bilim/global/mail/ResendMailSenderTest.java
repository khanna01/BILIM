package com.ssafy.bilim.global.mail;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

// 진짜 Resend 대신 테스트 안에서 띄운 작은 HTTP 서버로 요청 모양과 오류 처리를 확인
class ResendMailSenderTest {

    private static final Mail MAIL = new Mail("member@example.invalid", "제목", "<p>비밀 링크</p>", "비밀 링크");

    private final ObjectMapper json = new ObjectMapper();

    private HttpServer server;
    private int responseStatus = 200;

    // 서버가 받은 요청
    private String path;
    private Headers headers;
    private JsonNode body;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", exchange -> {
            path = exchange.getRequestURI().getPath();
            headers = exchange.getRequestHeaders();
            body = json.readTree(exchange.getRequestBody().readAllBytes());
            byte[] bytes = "{\"id\":\"1\",\"message\":\"test-key 비밀 링크\"}".getBytes();
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(responseStatus, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    private ResendMailSender sender(String key, String from) {
        return new ResendMailSender("http://127.0.0.1:" + server.getAddress().getPort(), key, from);
    }

    @Test
    void sendsMailInResendFormat() {
        sender(" test-key ", "bilim@example.invalid").send(MAIL);

        assertEquals("/emails", path);
        assertEquals("Bearer test-key", headers.getFirst("Authorization"));
        assertTrue(Integer.parseInt(headers.getFirst("Content-Length")) > 0);
        assertEquals("bilim-server", headers.getFirst("User-Agent"));
        assertEquals("빌림 <bilim@example.invalid>", body.path("from").asString());
        assertEquals("member@example.invalid", body.at("/to/0").asString());
        assertEquals("제목", body.path("subject").asString());
        assertEquals("<p>비밀 링크</p>", body.path("html").asString());
        assertEquals("비밀 링크", body.path("text").asString());
    }

    @Test
    void isConfiguredOnlyWithKeyAndSender() {
        assertTrue(sender("test-key", "bilim@example.invalid").isConfigured());
        assertFalse(sender(" ", "bilim@example.invalid").isConfigured());
        assertFalse(sender("test-key", "").isConfigured());
    }

    @Test
    void failureKeepsOnlyTheStatus() {
        for (int status : new int[]{401, 403, 422, 429, 500}) {
            responseStatus = status;
            assertFails("메일 발송 실패: HTTP " + status, sender("test-key", "bilim@example.invalid"));
        }
        server.stop(0);
        // 연결을 막 끊은 뒤라 예외 종류는 그때그때 다르다.
        assertFails("메일 발송 실패: ", sender("test-key", "bilim@example.invalid"));
        // 안내 문구를 그대로 둔 경우처럼 헤더에 넣을 수 없는 글자가 든 키
        assertFails("메일 발송 실패: IllegalArgumentException", sender("발급받은_키", "bilim@example.invalid"));
    }

    private void assertFails(String message, ResendMailSender sender) {
        var error = assertThrows(IllegalStateException.class, () -> sender.send(MAIL));
        assertTrue(error.getMessage().startsWith(message), error.getMessage());
        assertNull(error.getCause());
    }
}
