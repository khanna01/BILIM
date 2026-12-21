package com.ssafy.bilim.ai.client;

import com.ssafy.bilim.global.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

// 기본 AI가 실패하면(오류, 시간 초과, 빈 답) 예비 AI에 같은 요청을 한 번 더 보냄
// 예비 키가 없거나 예비를 허용하지 않은 요청은 기본 AI만 부름
@Slf4j
@RequiredArgsConstructor
class BackupAiClient implements AiClient {

    private final GmsAiClient main;
    private final GmsAiClient mainBeforeBackup; // 기본과 같은 AI. 예비가 답할 시간을 남기려고 덜 기다림
    private final GmsAiClient backup;

    @Override
    public String generate(AiRequest request) {
        if (!request.backupAllowed() || !backup.hasKey()) {
            return main.generate(request);
        }
        try {
            return mainBeforeBackup.generate(request);
        } catch (BusinessException e) {
            log.warn("예비 AI로 다시 요청");
            return backup.generate(request);
        }
    }
}
