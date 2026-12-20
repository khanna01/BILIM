package com.ssafy.bilim.admin.dto;

import com.ssafy.bilim.rentalattention.domain.AttentionType;

import java.time.LocalDateTime;

public record RentalAttentionItem(Long rentalId, Long memberId, String memberName,
                                  Long itemId, String itemName, String managementCode,
                                  AttentionType attentionType, LocalDateTime dueAt,
                                  LocalDateTime evaluatedAt) {}
