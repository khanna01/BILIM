package com.ssafy.bilim.rental.dto;

import java.time.LocalDateTime;
import java.util.List;

public record AdminRentalDetailResponse(Long memberId, RentalDetailResponse rental, List<Note> adminNotes) {
    public record Note(Long returnRequestId, Long authorId, String body, LocalDateTime createdAt) {}
}
