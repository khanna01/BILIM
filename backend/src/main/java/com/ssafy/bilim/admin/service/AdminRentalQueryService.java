package com.ssafy.bilim.admin.service;

import com.ssafy.bilim.admin.dto.AdminRentalResponse;
import com.ssafy.bilim.admin.dto.AdminRentalSearch;
import com.ssafy.bilim.admin.mapper.AdminRentalMapper;
import com.ssafy.bilim.global.dto.PageQuery;
import com.ssafy.bilim.global.dto.PageResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;

// 목록과 전체 건수를 같은 시점의 데이터로 읽기 위해 REPEATABLE_READ를 사용한다.
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class AdminRentalQueryService {
    private final AdminRentalMapper rentals;

    public PageResponse<AdminRentalResponse> getRentals(AdminRentalSearch search, PageQuery page) {
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        return PageResponse.of(rentals.findRentals(search, now, page), page, rentals.countRentals(search));
    }
}
