package com.ssafy.bilim.rental.dto;

public record RentalSummaryResponse(long unreturnedCount, long returnPendingCount, long overdueCount) {}
