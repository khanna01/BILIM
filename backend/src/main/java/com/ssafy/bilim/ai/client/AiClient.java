package com.ssafy.bilim.ai.client;

// AI 호출 창구. 쓰는 쪽은 어느 회사의 어떤 모델인지 몰라도 되고, 테스트에서는 가짜로 바꿔 끼움
public interface AiClient {

    // AI가 답한 글자를 그대로 돌려줌
    // 실패하면 BusinessException (AI_NOT_CONFIGURED: 키 없음, AI_REQUEST_FAILED: 호출 실패·시간 초과)
    // 응답까지 수십 초가 걸릴 수 있으므로 @Transactional 안에서 부르지 않음 (DB 연결을 계속 붙잡게 됨)
    String generate(AiRequest request);
}
