package com.ssafy.bilim.ai.client;

import com.ssafy.bilim.global.exception.BusinessException;
import com.ssafy.bilim.global.exception.ErrorCode;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.http.MediaType;
import org.springframework.http.client.BufferingClientHttpRequestFactory;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.databind.JsonNode;

// SSAFY GMS(여러 AI 회사의 API를 대신 호출해 주는 서버)로 요청
// OpenAI의 chat/completions 형식을 사용
@Slf4j
@Component
public class GmsAiClient implements AiClient {

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);

    private final RestClient restClient;
    private final String apiKey;
    private final String model;

    public GmsAiClient(@Value("${bilim.ai.base-url}") String baseUrl,
                       @Value("${bilim.ai.api-key}") String apiKey,
                       @Value("${bilim.ai.model}") String model,
                       @Value("${bilim.ai.read-timeout}") Duration readTimeout) {
        HttpClient httpClient = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(CONNECT_TIMEOUT)
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(readTimeout);

        // 본문 길이(Content-Length)를 함께 보내도록 다 만든 뒤에 전송. 길이 없는 요청을 거절하는 중계 서버가 있음
        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(new BufferingClientHttpRequestFactory(requestFactory))
                .build();
        this.apiKey = apiKey.strip();
        this.model = model;
    }

    @Override
    public String generate(AiRequest request) {
        // 키가 없어도 서버는 켜지고, AI 기능만 쓸 수 없음
        if (apiKey.isBlank()) {
            throw new BusinessException(ErrorCode.AI_NOT_CONFIGURED);
        }

        String answer;
        try {
            JsonNode response = restClient.post()
                    .uri("/chat/completions")
                    .headers(headers -> headers.setBearerAuth(apiKey))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(toBody(request))
                    .retrieve()
                    .body(JsonNode.class);
            answer = readAnswer(response);
            logUsage(response);
        } catch (RestClientResponseException e) {
            // 오류 본문에 키 일부가 섞여 올 수 있어 상태 코드만 기록
            log.warn("AI 호출 실패: HTTP {}", e.getStatusCode().value());
            throw new BusinessException(ErrorCode.AI_REQUEST_FAILED);
        } catch (RuntimeException e) {
            // 연결 실패·시간 초과·해석할 수 없는 응답·잘못된 글자가 든 키
            // 예외 메시지에 키가 들어 있을 수 있어 예외 종류만 기록
            log.warn("AI 호출 실패: {}", NestedExceptionUtils.getMostSpecificCause(e).getClass().getSimpleName());
            throw new BusinessException(ErrorCode.AI_REQUEST_FAILED);
        }

        if (answer.isBlank()) {
            log.warn("AI 호출 실패: 빈 응답");
            throw new BusinessException(ErrorCode.AI_REQUEST_FAILED);
        }
        return answer;
    }

    private Map<String, Object> toBody(AiRequest request) {
        List<Map<String, Object>> content = new ArrayList<>();
        content.add(Map.of("type", "text", "text", request.text()));

        // 사진은 따로 올리지 않고 글자(Base64)로 바꿔 요청 안에 넣음
        if (request.jpegImage() != null) {
            String dataUrl = "data:image/jpeg;base64," + Base64.getEncoder().encodeToString(request.jpegImage());
            content.add(Map.of("type", "image_url", "image_url", Map.of("url", dataUrl)));
        }

        Map<String, Object> body = new HashMap<>();
        body.put("model", model);
        body.put("messages", List.of(
                Map.of("role", "system", "content", request.instruction()),
                Map.of("role", "user", "content", content)));
        if (request.maxOutputTokens() != null) {
            body.put("max_completion_tokens", request.maxOutputTokens());
        }
        return body;
    }

    // 응답에서 답만 꺼냄: choices[0].message.content
    private String readAnswer(JsonNode response) {
        if (response == null) {
            return "";
        }
        return response.path("choices").path(0).path("message").path("content").asString("");
    }

    // 요금을 짐작할 수 있게 쓴 양만 기록. 질문과 답은 기록하지 않음
    // finish_reason이 length면 길이 제한에 걸려 답이 잘린 것
    private void logUsage(JsonNode response) {
        if (response != null) {
            log.info("AI 사용량: 입력 {}토큰, 출력 {}토큰, 종료 {}",
                    response.at("/usage/prompt_tokens").asInt(0),
                    response.at("/usage/completion_tokens").asInt(0),
                    response.at("/choices/0/finish_reason").asString("없음"));
        }
    }
}
