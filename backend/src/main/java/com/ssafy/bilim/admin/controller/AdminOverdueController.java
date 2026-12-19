package com.ssafy.bilim.admin.controller;

import com.ssafy.bilim.admin.dto.OverdueMemberResponse;
import com.ssafy.bilim.admin.dto.OverdueRentalResponse;
import com.ssafy.bilim.admin.service.OverdueQueryService;
import com.ssafy.bilim.global.dto.PageQuery;
import com.ssafy.bilim.global.dto.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
public class AdminOverdueController {
    private final OverdueQueryService queries;

    @Operation(summary = "연체 대여 목록 (관리자)")
    @GetMapping("/overdue-rentals")
    public PageResponse<OverdueRentalResponse> getOverdueRentals(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        return queries.getOverdueRentals(new PageQuery(page, size));
    }

    @Operation(summary = "연체 회원 목록 (관리자)")
    @GetMapping("/overdue-members")
    public PageResponse<OverdueMemberResponse> getOverdueMembers(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        return queries.getOverdueMembers(new PageQuery(page, size));
    }
}
