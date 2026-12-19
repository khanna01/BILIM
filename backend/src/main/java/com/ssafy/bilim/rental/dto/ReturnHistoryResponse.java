package com.ssafy.bilim.rental.dto;

import com.ssafy.bilim.rental.domain.ReturnRequestStatus;

import java.time.LocalDateTime;

public record ReturnHistoryResponse(Long returnRequestId, ReturnRequestStatus status, String memberMessage,
                                    LocalDateTime requestedAt, LocalDateTime resolvedAt, String publicReason) {}
