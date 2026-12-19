package com.ssafy.bilim.admin.service;

import com.ssafy.bilim.admin.dto.AdminDashboardResponse;
import com.ssafy.bilim.admin.dto.ItemStatusCount;
import com.ssafy.bilim.admin.mapper.AdminReturnRequestMapper;
import com.ssafy.bilim.admin.mapper.ItemCountMapper;
import com.ssafy.bilim.admin.mapper.OverdueMapper;
import com.ssafy.bilim.item.domain.ItemStatus;
import com.ssafy.bilim.rental.domain.ReturnRequestStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.EnumMap;
import java.util.Map;

// 현황 숫자는 연결된 목록의 total과 같은 건수 조회를 그대로 호출해 기준이 갈라지지 않게 한다 (NFR-15).
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class AdminDashboardService {
    private final AdminReturnRequestMapper requests;
    private final OverdueMapper overdue;
    private final ItemCountMapper items;

    public AdminDashboardResponse getDashboard() {
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        return new AdminDashboardResponse(
                requests.countRequests(ReturnRequestStatus.PENDING),
                overdue.countOverdueRentals(now),
                overdue.countOverdueMembers(now),
                overdue.countOverduePending(now),
                itemCounts());
    }

    // 물품이 없는 상태도 0으로 채워 화면이 항상 같은 항목을 받게 한다.
    private Map<ItemStatus, Long> itemCounts() {
        Map<ItemStatus, Long> counts = new EnumMap<>(ItemStatus.class);
        for (ItemStatus status : ItemStatus.values()) {
            counts.put(status, 0L);
        }
        for (ItemStatusCount row : items.countByStatus()) {
            counts.put(row.status(), row.count());
        }
        return counts;
    }
}
