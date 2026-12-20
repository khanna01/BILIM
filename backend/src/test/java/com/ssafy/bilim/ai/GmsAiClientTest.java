package com.ssafy.bilim.ai;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ssafy.bilim.ai.client.AiRequest;
import com.ssafy.bilim.ai.client.GmsAiClient;
import com.ssafy.bilim.global.exception.BusinessException;
import com.ssafy.bilim.global.exception.ErrorCode;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.time.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

// 진짜 GMS 대신 테스트 안에서 띄운 작은 HTTP 서버로 요청 모양과 오류 처리를 확인
class GmsAiClientTest {

    private static final String KEY = "test-key";

    private final ObjectMapper json = new ObjectMapper();

    private HttpServer server;
    private int responseStatus = 200;
    private String responseBody = "{\"choices\":[{\"message\":{\"content\":\"서울\"}}]}";
    private long delayMillis;

    // 서버가 받은 요청
    private String path;
    private String authorization;
    private String contentLength;
    private JsonNode body;
    private String bodyLength;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", exchange -> {
            path = exchange.getRequestURI().getPath();
            authorization = exchange.getRequestHeaders().getFirst("Authorization");
            contentLength = exchange.getRequestHeaders().getFirst("Content-Length");
            byte[] requestBody = exchange.getRequestBody().readAllBytes();
            bodyLength = String.valueOf(requestBody.length);
            body = json.readTree(requestBody);
            try {
                Thread.sleep(delayMillis);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            byte[] bytes = responseBody.getBytes();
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

    private GmsAiClient client(String key, Duration readTimeout) {
        String baseUrl = "http://127.0.0.1:" + server.getAddress().getPort() + "/v1";
        return new GmsAiClient(baseUrl, key, "test-model", readTimeout);
    }

    private void assertFails(ErrorCode code, GmsAiClient client) {
        BusinessException error = assertThrows(BusinessException.class,
                () -> client.generate(AiRequest.ofText("지시", "질문")));
        assertEquals(code, error.getErrorCode());
    }

    @Test
    void textOnlyRequestHasNoImage() {
        String answer = client(KEY, Duration.ofSeconds(10)).generate(AiRequest.ofText("짧게 답하세요.", "대한민국의 수도는?"));

        assertEquals("서울", answer);
        assertEquals("/v1/chat/completions", path);
        assertEquals("Bearer " + KEY, authorization);
        assertEquals(bodyLength, contentLength);
        assertEquals("test-model", body.path("model").asString());
        assertEquals("system", body.at("/messages/0/role").asString());
        assertEquals("짧게 답하세요.", body.at("/messages/0/content").asString());
        assertEquals("user", body.at("/messages/1/role").asString());
        assertEquals(1, body.at("/messages/1/content").size());
        assertEquals("대한민국의 수도는?", body.at("/messages/1/content/0/text").asString());
        assertTrue(body.path("max_completion_tokens").isMissingNode());
    }

    @Test
    void outputLimitIsSentOnlyWhenGiven() {
        client(KEY, Duration.ofSeconds(10)).generate(AiRequest.ofText("지시", "질문", 500));

        assertEquals(500, body.path("max_completion_tokens").asInt());
    }

    @Test
    void imageIsSentAsBase64DataUrl() {
        client(KEY, Duration.ofSeconds(10)).generate(AiRequest.ofImage("지시", "질문", new byte[]{1, 2, 3}));

        assertEquals("image_url", body.at("/messages/1/content/1/type").asString());
        assertEquals("data:image/jpeg;base64,AQID", body.at("/messages/1/content/1/image_url/url").asString());
    }

    @Test
    void blankOrMalformedKeyFailsWithoutCallingServer() {
        assertFails(ErrorCode.AI_NOT_CONFIGURED, client(" ", Duration.ofSeconds(10)));
        // 안내 문구를 그대로 둔 경우처럼 헤더에 넣을 수 없는 글자가 든 키
        assertFails(ErrorCode.AI_REQUEST_FAILED, client("발급받은_키", Duration.ofSeconds(10)));
        assertNull(path);
    }

    @Test
    void errorStatusAndUnexpectedBodyBecomeRequestFailed() {
        GmsAiClient client = client(KEY, Duration.ofSeconds(10));
        for (int status : new int[]{401, 429, 500}) {
            responseStatus = status;
            assertFails(ErrorCode.AI_REQUEST_FAILED, client);
        }
        responseStatus = 200;
        for (String wrong : new String[]{"{}", "{\"choices\":[]}", "<html>", "",
                "{\"choices\":[{\"message\":{\"content\":null}}]}"}) {
            responseBody = wrong;
            assertFails(ErrorCode.AI_REQUEST_FAILED, client);
        }
    }

    @Test
    void slowResponseBecomesRequestFailed() {
        delayMillis = 1_500;
        assertFails(ErrorCode.AI_REQUEST_FAILED, client(KEY, Duration.ofMillis(300)));
    }

    @Test
    void closedServerBecomesRequestFailed() {
        GmsAiClient client = client(KEY, Duration.ofSeconds(10));
        server.stop(0);
        assertFails(ErrorCode.AI_REQUEST_FAILED, client);
    }
}
