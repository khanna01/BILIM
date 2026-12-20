package com.ssafy.bilim.chat.dto;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

// AI에 보내는 본인의 대여. 이 네 가지뿐이고 관리번호·대여번호·회원 정보는 넣지 않음
// AI는 시각 계산을 틀릴 수 있어 한국 시간과 남은 시간을 서버가 글자로 만들어 줌
public record ChatRental(String itemName, String status, String dueAt, String timeLeft) {

    private static final ZoneId KOREA = ZoneId.of("Asia/Seoul");
    private static final DateTimeFormatter DUE_AT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd (E) HH:mm", Locale.KOREAN);

    // DB에서 읽은 값 (시각은 UTC). returnRequestedAt: 대기 중인 반납 신청의 시각, 없으면 null
    public record Row(String itemName, LocalDateTime dueAt, LocalDateTime returnRequestedAt, boolean overdue) {
    }

    // now: 연체를 판정한 조회와 같은 시각
    public static ChatRental of(Row row, LocalDateTime now) {
        boolean requested = row.returnRequestedAt() != null;
        String status = row.overdue() ? (requested ? "연체, 반납 신청함" : "연체") : (requested ? "반납 신청함" : "대여 중");
        // 초과 시간은 반납을 신청한 시각에서 멈춤
        Duration gap = Duration.between(row.dueAt(), requested ? row.returnRequestedAt() : now).abs();
        String timeLeft = row.overdue() ? format(gap) + " 지남"
                : requested ? "기한 안에 신청해 연체가 아님" : format(gap) + " 남음";
        String dueAt = row.dueAt().atOffset(ZoneOffset.UTC).atZoneSameInstant(KOREA).format(DUE_AT);
        return new ChatRental(row.itemName(), status, dueAt, timeLeft);
    }

    // 큰 단위 두 개까지. 화면의 초과 시간(frontend/src/utils/duration.js)과 같은 모양
    private static String format(Duration gap) {
        if (gap.toMinutes() < 1) {
            return "1분 미만";
        }
        String text = gap.toDays() > 0
                ? part(gap.toDays(), "일") + part(gap.toHoursPart(), "시간")
                : part(gap.toHoursPart(), "시간") + part(gap.toMinutesPart(), "분");
        return text.strip();
    }

    private static String part(long value, String unit) {
        return value == 0 ? "" : value + unit + " ";
    }
}
