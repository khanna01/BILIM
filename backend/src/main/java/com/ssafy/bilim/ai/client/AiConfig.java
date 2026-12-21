package com.ssafy.bilim.ai.client;

import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

// 기본 AI와 예비 AI를 어디에 연결할지 정함. 다른 코드에는 AiClient 하나만 보임
@Configuration
public class AiConfig {

    @Bean
    AiClient aiClient(@Value("${bilim.ai.base-url}") String baseUrl,
                      @Value("${bilim.ai.api-key}") String apiKey,
                      @Value("${bilim.ai.model}") String model,
                      @Value("${bilim.ai.read-timeout}") Duration readTimeout,
                      @Value("${bilim.ai.read-timeout-before-backup}") Duration readTimeoutBeforeBackup,
                      @Value("${bilim.ai.backup.base-url}") String backupBaseUrl,
                      @Value("${bilim.ai.backup.api-key}") String backupApiKey,
                      @Value("${bilim.ai.backup.model}") String backupModel,
                      @Value("${bilim.ai.backup.reasoning-effort}") String backupReasoningEffort,
                      @Value("${bilim.ai.backup.read-timeout}") Duration backupReadTimeout) {
        return new BackupAiClient(
                new GmsAiClient(baseUrl, apiKey, model, readTimeout),
                new GmsAiClient(baseUrl, apiKey, model, readTimeoutBeforeBackup),
                new GmsAiClient(backupBaseUrl, backupApiKey, backupModel, backupReadTimeout, backupReasoningEffort));
    }
}
