package com.ssafy.bilim.chat;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.ssafy.bilim.chat.dto.ChatRental;
import java.time.Duration;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

// AI에 보내는 상태·기한·남은 시간 글자 (연체 여부는 SQL이 정해서 넘어옴)
class ChatRentalTest {

    // UTC 12월 21일 15:30 = 한국 시간 12월 22일 00:30
    private static final LocalDateTime DUE = LocalDateTime.of(2026, 12, 21, 15, 30);

    private static String timeLeft(Duration left) {
        LocalDateTime now = DUE.minus(left);
        return ChatRental.of(new ChatRental.Row("카메라", DUE, null, left.isNegative()), now).timeLeft();
    }

    @Test
    void dueAtIsKoreanTimeAndDateCanDiffer() {
        assertEquals(new ChatRental("카메라", "대여 중", "2026-12-22 (화) 00:30", "1일 3시간 남음"),
                ChatRental.of(new ChatRental.Row("카메라", DUE, null, false), DUE.minusHours(27).minusMinutes(59)));
    }

    @Test
    void timeLeftUsesTwoLargestUnits() {
        assertEquals("7일 남음", timeLeft(Duration.ofDays(7)));
        assertEquals("6일 23시간 남음", timeLeft(Duration.ofDays(7).minusSeconds(1)));
        assertEquals("2시간 5분 남음", timeLeft(Duration.ofMinutes(125)));
        assertEquals("2시간 남음", timeLeft(Duration.ofMinutes(120)));
        assertEquals("1분 미만 남음", timeLeft(Duration.ZERO));
        assertEquals("1분 미만 지남", timeLeft(Duration.ofSeconds(-1)));
        assertEquals("45분 지남", timeLeft(Duration.ofMinutes(-45)));
        assertEquals("1일 지남", timeLeft(Duration.ofMinutes(-24 * 60 - 10)));
    }

    @Test
    void pendingRequestStopsTheClock() {
        LocalDateTime now = DUE.plusDays(3);
        ChatRental onTime = ChatRental.of(new ChatRental.Row("카메라", DUE, DUE, false), now);
        assertEquals("반납 신청함", onTime.status());
        assertEquals("기한 안에 신청해 연체가 아님", onTime.timeLeft());

        ChatRental late = ChatRental.of(new ChatRental.Row("카메라", DUE, DUE.plusHours(2), true), now);
        assertEquals("연체, 반납 신청함", late.status());
        assertEquals("2시간 지남", late.timeLeft());
    }
}
