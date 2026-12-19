package com.ssafy.bilim.rental.controller;

import com.ssafy.bilim.global.security.AuthenticatedMember;
import com.ssafy.bilim.rental.dto.AdminRentalDetailResponse;
import com.ssafy.bilim.rental.dto.CompleteReturnRequest;
import com.ssafy.bilim.rental.dto.CompleteReturnResponse;
import com.ssafy.bilim.rental.service.RentalQueryService;
import com.ssafy.bilim.rental.service.ReturnRequestService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/admin")
public class AdminReturnController {
    private final ReturnRequestService returns;
    private final RentalQueryService queries;

    @Operation(summary = "관리자 실물 회수 확인 및 반납 완료")
    @PatchMapping("/return-requests/{requestId}/complete")
    public CompleteReturnResponse complete(
            @Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedMember admin,
            @PathVariable Long requestId, @Valid @RequestBody CompleteReturnRequest input) {
        return returns.complete(admin.memberId(), requestId, input);
    }

    @Operation(summary = "관리자 대여 상세 및 내부 메모")
    @GetMapping("/rentals/{rentalId}")
    public AdminRentalDetailResponse detail(
            @Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedMember member,
            @PathVariable Long rentalId) {
        return queries.adminDetail(member.memberId(), rentalId);
    }
}
