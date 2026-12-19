package com.ssafy.bilim.admin.dto;

import java.time.LocalDateTime;

// overdueMinutes: 반납 신청이 대기 중이면 신청 시각까지, 없으면 조회 시각까지의 초과 시간
public record OverdueRentalResponse(Long rentalId, Long memberId, String memberName,
                                    Long itemId, String itemName, String managementCode,
                                    LocalDateTime rentedAt, LocalDateTime dueAt,
                                    boolean returnPending, long overdueMinutes) {}
