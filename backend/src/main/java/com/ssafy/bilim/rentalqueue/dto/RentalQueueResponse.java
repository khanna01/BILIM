package com.ssafy.bilim.rentalqueue.dto;

import com.ssafy.bilim.rentalqueue.domain.RentalQueueStatus;

import java.time.LocalDateTime;

// resultCode: 처리 전에는 null. waitingAhead: 내 앞에 남은 접수 수이며 처리가 끝나면 null
public record RentalQueueResponse(Long queueId, Long itemId, RentalQueueStatus status, String resultCode,
                                  Long rentalId, Integer waitingAhead,
                                  LocalDateTime requestedAt, LocalDateTime processedAt) {
}
