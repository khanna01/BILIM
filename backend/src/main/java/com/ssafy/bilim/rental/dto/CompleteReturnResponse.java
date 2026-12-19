package com.ssafy.bilim.rental.dto;

import com.ssafy.bilim.item.domain.ItemStatus;
import com.ssafy.bilim.rental.domain.ReturnRequestStatus;

import java.time.LocalDateTime;

public record CompleteReturnResponse(Long returnRequestId, Long rentalId, ReturnRequestStatus status,
                                     ItemStatus itemStatus, LocalDateTime returnEffectiveAt,
                                     LocalDateTime returnedAt) {}
