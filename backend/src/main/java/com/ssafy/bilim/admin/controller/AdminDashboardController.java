package com.ssafy.bilim.admin.controller;

import com.ssafy.bilim.admin.dto.AdminDashboardResponse;
import com.ssafy.bilim.admin.service.AdminDashboardService;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/dashboard")
@RequiredArgsConstructor
public class AdminDashboardController {
    private final AdminDashboardService dashboard;

    @Operation(summary = "관리 현황 집계 (관리자)")
    @GetMapping
    public AdminDashboardResponse getDashboard() {
        return dashboard.getDashboard();
    }
}
