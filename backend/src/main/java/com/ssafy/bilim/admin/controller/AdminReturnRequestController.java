package com.ssafy.bilim.admin.controller;

import com.ssafy.bilim.admin.dto.AdminReturnRequestResponse;
import com.ssafy.bilim.admin.service.AdminReturnRequestQueryService;
import com.ssafy.bilim.global.dto.PageQuery;
import com.ssafy.bilim.global.dto.PageResponse;
import com.ssafy.bilim.rental.domain.ReturnRequestStatus;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/return-requests")
@RequiredArgsConstructor
public class AdminReturnRequestController {
    private final AdminReturnRequestQueryService queries;

    @Operation(summary = "반납 신청 목록 (관리자)")
    @GetMapping
    public PageResponse<AdminReturnRequestResponse> getRequests(
            @RequestParam(defaultValue = "PENDING") ReturnRequestStatus status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        return queries.getRequests(status, new PageQuery(page, size));
    }
}
