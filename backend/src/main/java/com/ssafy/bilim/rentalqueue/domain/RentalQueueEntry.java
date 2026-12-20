package com.ssafy.bilim.rentalqueue.domain;

// 처리를 기다리는 접수 한 건
public record RentalQueueEntry(Long id, Long itemId, Long memberId, Integer rentalDays) {
}
