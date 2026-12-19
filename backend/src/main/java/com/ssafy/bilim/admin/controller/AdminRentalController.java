package com.ssafy.bilim.admin.controller;

import com.ssafy.bilim.admin.dto.AdminRentalResponse;
import com.ssafy.bilim.admin.dto.AdminRentalSearch;
import com.ssafy.bilim.admin.dto.RentalProgress;
import com.ssafy.bilim.admin.service.AdminRentalQueryService;
import com.ssafy.bilim.global.dto.PageQuery;
import com.ssafy.bilim.global.dto.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/rentals")
@RequiredArgsConstructor
public class AdminRentalController {
    private final AdminRentalQueryService queries;

    @Operation(summary = "전체 대여 목록 (관리자)")
    @GetMapping
    public PageResponse<AdminRentalResponse> getRentals(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) RentalProgress progress,
            @RequestParam(required = false) Long itemId,
            @RequestParam(required = false) Long memberId,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        return queries.getRentals(new AdminRentalSearch(keyword, progress, itemId, memberId),
                new PageQuery(page, size));
    }
}
