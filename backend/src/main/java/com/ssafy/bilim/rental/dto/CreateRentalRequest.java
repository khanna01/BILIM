package com.ssafy.bilim.rental.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

// POST /api/v1/rentals 방식으로 요청이 가기 때문에 itemId도 본문에 추가
public record CreateRentalRequest(@NotNull @Positive Long itemId, @NotNull @Min(1) @Max(7) Integer rentalDays) {
}
