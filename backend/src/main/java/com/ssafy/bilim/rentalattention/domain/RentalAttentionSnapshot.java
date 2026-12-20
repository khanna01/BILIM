package com.ssafy.bilim.rentalattention.domain;

import java.time.LocalDateTime;

public record RentalAttentionSnapshot(
        Long id,
        LocalDateTime snapshotAt,
        Long rentalId,
        AttentionType attentionType,
        LocalDateTime dueAtSnapshot,
        LocalDateTime evaluatedAt,
        LocalDateTime generatedAt
) {}
