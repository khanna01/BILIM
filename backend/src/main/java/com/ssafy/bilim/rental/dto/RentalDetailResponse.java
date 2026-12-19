package com.ssafy.bilim.rental.dto;

import java.time.LocalDateTime;
import java.util.List;

public record RentalDetailResponse(Long rentalId, Long itemId, String itemName, String managementCode,
                                   int rentalDays, LocalDateTime rentedAt, LocalDateTime dueAt,
                                   LocalDateTime returnEffectiveAt, LocalDateTime returnedAt,
                                   List<ReturnHistoryResponse> returnHistory, boolean returnPending,
                                   boolean overdue, boolean returnedLate) {}
