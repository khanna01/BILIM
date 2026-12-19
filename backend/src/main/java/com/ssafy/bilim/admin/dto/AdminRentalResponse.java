package com.ssafy.bilim.admin.dto;

import java.time.LocalDateTime;

// 반납 대기와 연체는 동시에 해당할 수 있으므로 하나의 상태로 합치지 않는다.
// overdue는 현재 연체, returnedLate는 완료된 대여의 과거 지연 반납이라 함께 true가 되지 않는다.
public record AdminRentalResponse(Long rentalId, Long memberId, String memberName,
                                  Long itemId, String itemName, String managementCode,
                                  LocalDateTime rentedAt, LocalDateTime dueAt, LocalDateTime returnedAt,
                                  boolean returnPending, boolean overdue, boolean returnedLate) {}
