package com.ssafy.bilim.rental.dto;

import java.time.LocalDateTime;

public record MyRentalResponse(Long rentalId, Long itemId, String itemName, String managementCode,
                               LocalDateTime rentedAt, LocalDateTime dueAt, LocalDateTime returnEffectiveAt,
                               LocalDateTime returnedAt, boolean returnPending, boolean overdue,
                               boolean returnedLate, long overdueSeconds, Long pendingReturnRequestId,
                               String translatedName) {}
