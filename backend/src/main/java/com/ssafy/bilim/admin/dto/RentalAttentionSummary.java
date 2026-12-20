package com.ssafy.bilim.admin.dto;

import java.time.LocalDateTime;

public record RentalAttentionSummary(LocalDateTime snapshotAt, Integer dueSoonHours,
                                     long overdueCount, long dueSoonCount) {}
