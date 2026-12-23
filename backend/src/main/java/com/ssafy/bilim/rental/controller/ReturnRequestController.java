package com.ssafy.bilim.rental.controller;

import com.ssafy.bilim.admin.dto.RentalProgress;
import com.ssafy.bilim.global.dto.PageQuery;
import com.ssafy.bilim.global.dto.PageResponse;
import com.ssafy.bilim.global.security.AuthenticatedMember;
import com.ssafy.bilim.rental.dto.CreateReturnRequest;
import com.ssafy.bilim.rental.dto.MyRentalResponse;
import com.ssafy.bilim.rental.dto.RentalDetailResponse;
import com.ssafy.bilim.rental.dto.RentalSummaryResponse;
import com.ssafy.bilim.rental.dto.ReturnRequestResponse;
import com.ssafy.bilim.rental.service.RentalQueryService;
import com.ssafy.bilim.rental.service.ReturnRequestService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/rentals")
public class ReturnRequestController {
    private final ReturnRequestService returns;
    private final RentalQueryService queries;

    @Operation(summary = "내 대여 목록")
    @GetMapping
    public PageResponse<MyRentalResponse> list(
            @Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedMember member,
            @RequestParam(required = false) String locale,
            @RequestParam(defaultValue = "UNRETURNED") RentalProgress progress,
            @RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "10") int size) {
        if (locale != null) return queries.memberRentals(member.memberId(), progress, new PageQuery(page, size), locale);
        return queries.memberRentals(member.memberId(), progress, new PageQuery(page, size));
    }

    @Operation(summary = "내 미반납·반납 대기·현재 연체 건수")
    @GetMapping("/summary")
    public RentalSummaryResponse summary(
            @Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedMember member) {
        return queries.memberSummary(member.memberId());
    }

    @Operation(summary = "본인 대여 반납 신청")
    @PostMapping("/{rentalId}/return-requests")
    @ResponseStatus(HttpStatus.CREATED)
    public ReturnRequestResponse apply(
            @Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedMember member,
            @PathVariable Long rentalId, @Valid @RequestBody(required = false) CreateReturnRequest input) {
        return returns.apply(member.memberId(), rentalId, input == null ? null : input.memberMessage());
    }

    @Operation(summary = "본인의 대기 중인 반납 신청 취소")
    @PatchMapping("/{rentalId}/return-requests/{requestId}/cancel")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancel(
            @Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedMember member,
            @PathVariable Long rentalId, @PathVariable Long requestId) {
        returns.cancel(member.memberId(), rentalId, requestId);
    }

    @Operation(summary = "본인 대여 상세 및 반납 이력")
    @GetMapping("/{rentalId}")
    public RentalDetailResponse detail(
            @Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedMember member,
            @PathVariable Long rentalId) {
        return queries.memberDetail(member.memberId(), rentalId);
    }
}
