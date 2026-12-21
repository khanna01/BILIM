package com.ssafy.bilim.ai;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ssafy.bilim.ai.client.AiClient;
import com.ssafy.bilim.ai.client.AiConfig;
import com.ssafy.bilim.ai.client.AiRequest;
import com.ssafy.bilim.global.exception.BusinessException;
import com.ssafy.bilim.global.exception.ErrorCode;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.convert.ApplicationConversionService;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

// 가짜 AI 서버 두 대(기본, 예비)로 언제 예비로 넘어가는지 확인. 설정 값부터 실제와 같은 방식으로 조립
@ExtendWith(OutputCaptureExtension.class)
class BackupAiClientTest {

    private static final AiRequest CHAT = AiRequest.ofText("지시", "질문", 3000).withBackup();
    private static final AiRequest DRAFT = AiRequest.ofImage("지시", "사진", new byte[]{1});

    private final FakeAi main = new FakeAi("기본 답");
    private final FakeAi backup = new FakeAi("예비 답");
    private String mainKey = "main-key";
    private String backupKey = "backup-key";

    @BeforeEach
    void start() throws IOException {
        main.start();
        backup.start();
    }

    @AfterEach
    void stop() {
        main.stop();
        backup.stop();
    }

    private String ask(AiRequest request) {
        String[] answer = new String[1];
        run(client -> answer[0] = client.generate(request));
        return answer[0];
    }

    private void run(Consumer<AiClient> test) {
        new ApplicationContextRunner().withUserConfiguration(AiConfig.class)
                // "3s" 같은 값을 Duration으로 읽음. 실제 서버에서는 스프링 부트가 켜 줌
                .withInitializer(context -> context.getBeanFactory()
                        .setConversionService(ApplicationConversionService.getSharedInstance()))
                .withPropertyValues(
                        "bilim.ai.base-url=" + main.url(), "bilim.ai.api-key=" + mainKey, "bilim.ai.model=main-model",
                        "bilim.ai.read-timeout=3s", "bilim.ai.read-timeout-before-backup=300ms",
                        "bilim.ai.backup.base-url=" + backup.url(), "bilim.ai.backup.api-key=" + backupKey,
                        "bilim.ai.backup.model=backup-model", "bilim.ai.backup.reasoning-effort=low",
                        "bilim.ai.backup.read-timeout=500ms")
                .run(context -> test.accept(context.getBean(AiClient.class))); // 빈이 둘 이상이면 여기서 실패
    }

    private void assertFails(AiRequest request) {
        assertFails(ErrorCode.AI_REQUEST_FAILED, request);
    }

    private void assertFails(ErrorCode code, AiRequest request) {
        run(client -> {
            BusinessException error = assertThrows(BusinessException.class, () -> client.generate(request));
            assertEquals(code, error.getErrorCode());
        });
    }

    @Test
    void backupIsNotCalledWhileMainAnswers() {
        assertEquals("기본 답", ask(CHAT));
        assertEquals(0, backup.calls);
        assertEquals("Bearer main-key", main.authorization);
        assertTrue(main.body.path("reasoning_effort").isMissingNode());
    }

    @Test
    void errorOrEmptyAnswerFallsBackOnce() {
        for (int status : new int[]{400, 401, 429, 500, 529}) {
            main.status = status;
            assertEquals("예비 답", ask(CHAT));
        }
        main.status = 200;
        main.answer = "";
        assertEquals("예비 답", ask(CHAT));
        assertEquals(6, main.calls);
        assertEquals(6, backup.calls);
    }

    @Test
    void slowOrClosedMainFallsBack() {
        main.delayMillis = 1_000; // 예비가 있을 때의 제한(0.3초)보다 늦음
        assertEquals("예비 답", ask(CHAT));
        main.stop();
        assertEquals("예비 답", ask(CHAT));
    }

    // 같은 요청을 그대로 보내되 키와 모델은 섞이지 않음
    @Test
    void backupGetsSameRequestWithItsOwnKeyAndSettings() {
        main.status = 500;
        ask(CHAT);
        assertEquals("Bearer backup-key", backup.authorization);
        assertEquals("backup-model", backup.body.path("model").asString());
        assertEquals("low", backup.body.path("reasoning_effort").asString());
        assertEquals(3000, backup.body.path("max_completion_tokens").asInt());
        assertEquals(main.body.path("messages"), backup.body.path("messages"));
    }

    @Test
    void bothFailingBecomesRequestFailed() {
        main.status = 500;
        backup.status = 500;
        assertFails(CHAT);
        assertEquals(1, backup.calls);
    }

    // 예비 키가 없으면 지금까지와 같음: 기본만 부르고 원래 제한 시간(3초)까지 기다림
    @Test
    void withoutBackupKeyOnlyMainIsUsed() {
        backupKey = " ";
        main.delayMillis = 600;
        assertEquals("기본 답", ask(CHAT));
        main.status = 500;
        assertFails(CHAT);
        assertEquals(0, backup.calls);
    }

    @Test
    void missingMainKeyUsesBackup() {
        mainKey = "";
        assertEquals("예비 답", ask(CHAT));
        assertFails(ErrorCode.AI_NOT_CONFIGURED, DRAFT); // 사진 초안은 예비를 쓰지 않음
        backupKey = "";
        assertFails(ErrorCode.AI_NOT_CONFIGURED, CHAT);
        assertEquals(0, main.calls);
    }

    @Test
    void requestWithoutBackupStaysOnMain() {
        main.delayMillis = 600;
        assertEquals("기본 답", ask(DRAFT));
        main.status = 500;
        assertFails(DRAFT);
        assertEquals(0, backup.calls);
    }

    // 요금은 생각한 토큰에도 붙음. completion_tokens에 그 양이 빠져 와도 전체에서 입력을 뺀 값으로 기록
    @Test
    void usageLogIncludesThinkingTokensAndNeverKeys(CapturedOutput output) {
        main.status = 500;
        backup.usage = "{\"prompt_tokens\":100,\"completion_tokens\":20,\"total_tokens\":150}";
        ask(CHAT);
        assertTrue(output.getAll().contains("AI 사용량: 입력 100토큰, 출력 50토큰, 종료 stop, 모델 backup-model"));
        assertFalse(output.getAll().contains("main-key"));
        assertFalse(output.getAll().contains("backup-key"));
    }

    private static class FakeAi {

        private final ObjectMapper json = new ObjectMapper();
        private final ExecutorService threads = Executors.newCachedThreadPool();
        private HttpServer server;

        volatile int status = 200;
        volatile String answer;
        volatile String usage = "{}";
        volatile long delayMillis;

        volatile int calls;
        volatile String authorization;
        volatile JsonNode body;

        FakeAi(String answer) {
            this.answer = answer;
        }

        void start() throws IOException {
            server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
            server.setExecutor(threads);
            server.createContext("/", exchange -> {
                calls++;
                authorization = exchange.getRequestHeaders().getFirst("Authorization");
                body = json.readTree(exchange.getRequestBody().readAllBytes());
                try {
                    Thread.sleep(delayMillis);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                byte[] bytes = ("{\"choices\":[{\"message\":{\"content\":\"" + answer
                        + "\"},\"finish_reason\":\"stop\"}],\"usage\":" + usage + "}").getBytes();
                exchange.getResponseHeaders().add("Content-Type", "application/json");
                exchange.sendResponseHeaders(status, bytes.length);
                exchange.getResponseBody().write(bytes);
                exchange.close();
            });
            server.start();
        }

        String url() {
            return "http://127.0.0.1:" + server.getAddress().getPort() + "/v1";
        }

        void stop() {
            server.stop(0);
            threads.shutdownNow();
        }
    }
}
