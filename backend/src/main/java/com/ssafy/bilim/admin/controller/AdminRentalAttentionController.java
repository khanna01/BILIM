package com.ssafy.bilim.admin.controller;

import com.ssafy.bilim.admin.dto.RentalAttentionPage;
import com.ssafy.bilim.admin.dto.RentalAttentionSummary;
import com.ssafy.bilim.admin.service.AdminRentalAttentionQueryService;
import com.ssafy.bilim.global.dto.PageQuery;
import com.ssafy.bilim.rentalattention.domain.AttentionType;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/rental-attention")
@RequiredArgsConstructor
public class AdminRentalAttentionController {
    private final AdminRentalAttentionQueryService queries;

    @Operation(summary = "최근 성공한 연체·반납 임박 집계 요약 (관리자)")
    @GetMapping("/summary")
    public RentalAttentionSummary summary() {
        return queries.summary();
    }

    @Operation(summary = "최근 성공한 연체·반납 임박 집계 목록 (관리자)")
    @GetMapping
    public RentalAttentionPage list(@RequestParam(required = false) AttentionType type,
                                    @RequestParam(defaultValue = "1") int page,
                                    @RequestParam(defaultValue = "20") int size) {
        return queries.list(type, new PageQuery(page, size));
    }
}
