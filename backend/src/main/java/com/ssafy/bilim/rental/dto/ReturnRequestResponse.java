package com.ssafy.bilim.rental.dto;

import com.ssafy.bilim.rental.domain.ReturnRequestStatus;

import java.time.LocalDateTime;

public record ReturnRequestResponse(Long returnRequestId, Long rentalId, ReturnRequestStatus status,
                                    LocalDateTime requestedAt, String itemName, String managementCode) {}
