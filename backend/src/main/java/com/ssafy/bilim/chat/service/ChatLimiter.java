package com.ssafy.bilim.chat.service;

import com.ssafy.bilim.global.exception.BusinessException;
import com.ssafy.bilim.global.exception.ErrorCode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;

// AI는 부를 때마다 요금이 나가므로 질문 횟수를 제한
// 서버가 한 대라 DB 대신 메모리로 셈. 서버를 다시 켜면 0부터 다시 셈
// 여러 요청이 동시에 와도 검사와 증가가 나뉘지 않도록 메서드마다 synchronized를 붙임
@Component
public class ChatLimiter {

    static final int MEMBER_DAILY_LIMIT = 20;
    static final int TOTAL_DAILY_LIMIT = 200;
    // 답을 기다리는 요청은 서버 스레드(기본 최대 200개)를 하나씩 붙잡으므로, 다른 기능이 쓸 자리를 남겨 둠
    static final int MAX_IN_PROGRESS = 40;

    private static final ZoneId KOREA = ZoneId.of("Asia/Seoul");

    private final Map<Long, Integer> countByMember = new HashMap<>();
    private final Set<Long> inProgress = new HashSet<>(); // 답을 기다리는 회원
    private int totalCount;
    private LocalDate countedDate;

    // 질문 한 번을 쓰고 오늘 남은 횟수를 돌려줌. 쓸 수 없으면 429
    // 성공하면 처리가 끝난 뒤 반드시 finish를 불러야 함
    public synchronized int start(Long memberId) {
        resetIfNewDay();

        int memberCount = countByMember.getOrDefault(memberId, 0);
        if (memberCount >= MEMBER_DAILY_LIMIT) {
            throw new BusinessException(ErrorCode.CHAT_LIMIT_EXCEEDED);
        }
        if (totalCount >= TOTAL_DAILY_LIMIT) {
            throw new BusinessException(ErrorCode.CHAT_CLOSED);
        }
        // 한 회원은 한 번에 하나씩만 물을 수 있음
        if (inProgress.contains(memberId) || inProgress.size() >= MAX_IN_PROGRESS) {
            throw new BusinessException(ErrorCode.CHAT_BUSY);
        }

        countByMember.put(memberId, memberCount + 1);
        totalCount++;
        inProgress.add(memberId);
        return Math.min(MEMBER_DAILY_LIMIT - memberCount - 1, TOTAL_DAILY_LIMIT - totalCount);
    }

    // 답을 기다리는 자리만 비움. AI가 실패했어도 요금은 나갔을 수 있어 횟수는 돌려주지 않음
    public synchronized void finish(Long memberId) {
        inProgress.remove(memberId);
    }

    // 횟수만 0으로. 자정을 넘겨 답을 기다리는 회원의 자리는 그대로 둠
    private void resetIfNewDay() {
        LocalDate today = today();
        if (!today.equals(countedDate)) {
            countByMember.clear();
            totalCount = 0;
            countedDate = today;
        }
    }

    // 테스트에서 날짜를 바꿔 볼 수 있게 나눠 둠
    LocalDate today() {
        return LocalDate.now(KOREA);
    }
}
