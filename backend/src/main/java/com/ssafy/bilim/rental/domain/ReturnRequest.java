package com.ssafy.bilim.rental.domain;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.time.LocalDateTime;

@Getter
@RequiredArgsConstructor
public class ReturnRequest {
    private Long id;
    private final Long rentalId;
    private final String memberMessage;
    private final LocalDateTime requestedAt;
}
