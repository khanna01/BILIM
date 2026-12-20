package com.ssafy.bilim.chat.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.ssafy.bilim.global.exception.BusinessException;
import com.ssafy.bilim.global.exception.ErrorCode;
import java.time.LocalDate;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class ChatLimiterTest {

    private LocalDate today = LocalDate.of(2026, 12, 20);

    private final ChatLimiter limiter = new ChatLimiter() {
        @Override
        LocalDate today() {
            return today;
        }
    };

    private int ask(long memberId) {
        int remaining = limiter.start(memberId);
        limiter.finish(memberId);
        return remaining;
    }

    private void assertRejected(ErrorCode code, long memberId) {
        assertEquals(code, assertThrows(BusinessException.class, () -> limiter.start(memberId)).getErrorCode());
    }

    @Test
    void memberLimitIsCountedPerMember() {
        for (int left = ChatLimiter.MEMBER_DAILY_LIMIT - 1; left >= 0; left--) {
            assertEquals(left, ask(1));
        }
        assertRejected(ErrorCode.CHAT_LIMIT_EXCEEDED, 1);
        assertEquals(19, ask(2));
    }

    @Test
    void totalLimitStopsMembersWhoHaveNotAsked() {
        for (int i = 1; i < ChatLimiter.TOTAL_DAILY_LIMIT; i++) {
            ask(i);
        }
        // 회원에게 남은 19회보다 전체에 남은 횟수가 적으면 적은 쪽을 알려 줌
        assertEquals(0, ask(998));
        assertRejected(ErrorCode.CHAT_CLOSED, 999);
    }

    @Test
    void countsStartOverOnNextDayButWaitingMemberStays() {
        for (int i = 1; i < ChatLimiter.MEMBER_DAILY_LIMIT; i++) {
            ask(1);
        }
        limiter.start(1L);

        today = today.plusDays(1);
        assertRejected(ErrorCode.CHAT_BUSY, 1);
        limiter.finish(1L);
        assertEquals(19, ask(1));
    }

    @Test
    void memberAsksOneAtATime() {
        limiter.start(1L);
        assertRejected(ErrorCode.CHAT_BUSY, 1);

        limiter.finish(1L);
        assertEquals(18, limiter.start(1L)); // 거절된 시도는 세지 않음
    }

    @Test
    void waitingQuestionsAreLimited() {
        for (long id = 0; id < ChatLimiter.MAX_IN_PROGRESS; id++) {
            limiter.start(id);
        }
        assertRejected(ErrorCode.CHAT_BUSY, 999);

        limiter.finish(0L);
        assertEquals(19, limiter.start(999L));
    }

    // 여러 요청이 동시에 와도 전체 한도를 넘지 않음
    @Test
    void concurrentQuestionsDoNotExceedTotalLimit() throws Exception {
        AtomicInteger accepted = new AtomicInteger();
        CountDownLatch ready = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(16)) { // 동시 처리 한도(20)보다 적게
            for (long id = 0; id < ChatLimiter.TOTAL_DAILY_LIMIT * 2; id++) {
                long memberId = id;
                pool.submit(() -> {
                    ready.await();
                    ask(memberId);
                    return accepted.incrementAndGet();
                });
            }
            ready.countDown();
            pool.shutdown();
            pool.awaitTermination(10, TimeUnit.SECONDS);
        }
        assertEquals(ChatLimiter.TOTAL_DAILY_LIMIT, accepted.get());
    }
}
