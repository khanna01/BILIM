package com.ssafy.bilim.admin.service;

import com.ssafy.bilim.admin.dto.OverdueMemberResponse;
import com.ssafy.bilim.admin.dto.OverdueRentalResponse;
import com.ssafy.bilim.admin.mapper.OverdueMapper;
import com.ssafy.bilim.global.dto.PageQuery;
import com.ssafy.bilim.global.dto.PageResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class OverdueQueryService {
    private final OverdueMapper overdue;

    public PageResponse<OverdueRentalResponse> getOverdueRentals(PageQuery page) {
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        return PageResponse.of(overdue.findOverdueRentals(now, page), page, overdue.countOverdueRentals(now));
    }

    public PageResponse<OverdueMemberResponse> getOverdueMembers(PageQuery page) {
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        return PageResponse.of(overdue.findOverdueMembers(now, page), page, overdue.countOverdueMembers(now));
    }
}
