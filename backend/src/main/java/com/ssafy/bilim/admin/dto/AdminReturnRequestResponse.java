package com.ssafy.bilim.admin.dto;

import com.ssafy.bilim.rental.domain.ReturnRequestStatus;

import java.time.LocalDateTime;

public record AdminReturnRequestResponse(Long returnRequestId, Long rentalId, Long memberId, String memberName,
                                         Long itemId, String itemName, String managementCode,
                                         ReturnRequestStatus status, String memberMessage,
                                         LocalDateTime dueAt, LocalDateTime requestedAt, LocalDateTime resolvedAt) {}
