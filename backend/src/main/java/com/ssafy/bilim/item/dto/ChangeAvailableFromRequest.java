package com.ssafy.bilim.item.dto;

import jakarta.validation.constraints.NotNull;

import java.time.OffsetDateTime;

// 한국 시각과 UTC를 헷갈려 9시간 어긋나지 않도록 시간대가 붙은 값만 받는다. 예: 2026-12-24T10:30:00+09:00
public record ChangeAvailableFromRequest(@NotNull(message = "오픈 시각을 입력해주세요.") OffsetDateTime availableFrom) {
}
