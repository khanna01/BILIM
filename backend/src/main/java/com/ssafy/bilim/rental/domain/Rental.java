package com.ssafy.bilim.rental.domain;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Rental {
    private Long id;
    private Long memberId;
    private Long itemId;
    private Integer rentalDays;
    private String itemNameSnapshot;
    private String managementCodeSnapshot;
    private LocalDateTime rentedAt;
    private LocalDateTime dueAt;
    private LocalDateTime returnedAt;
    private LocalDateTime returnEffectiveAt;
    private LocalDateTime createdAt;

    public Rental(Long memberId, Long itemId, Integer rentalDays,  String itemNameSnapshot, String managementCodeSnapshot, LocalDateTime rentedAt) {
        this.memberId = memberId;
        this.itemId = itemId;
        this.rentalDays = rentalDays;
        this.itemNameSnapshot = itemNameSnapshot;
        this.managementCodeSnapshot = managementCodeSnapshot;
        this.rentedAt = rentedAt;
        this.dueAt = rentedAt.plusDays(rentalDays);
    }
}
