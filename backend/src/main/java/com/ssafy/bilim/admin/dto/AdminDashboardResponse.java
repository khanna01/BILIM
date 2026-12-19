package com.ssafy.bilim.admin.dto;

import com.ssafy.bilim.item.domain.ItemStatus;

import java.util.Map;

// 반납 대기와 연체는 겹칠 수 있으므로 합산하지 않는다. 겹치는 건수는 overduePendingCount이다.
public record AdminDashboardResponse(long returnPendingCount, long overdueRentalCount,
                                     long overdueMemberCount, long overduePendingCount,
                                     Map<ItemStatus, Long> itemCounts) {}
