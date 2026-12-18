package com.ssafy.bilim.rental.controller;

import com.ssafy.bilim.global.security.AuthenticatedMember;
import com.ssafy.bilim.rental.dto.RentalDetailResponse;
import com.ssafy.bilim.rental.dto.CreateReturnRequest;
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

    @Operation(summary = "본인 대여 반납 신청")
    @PostMapping("/{rentalId}/return-requests")
    @ResponseStatus(HttpStatus.CREATED)
    public ReturnRequestResponse apply(
            @Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedMember member,
            @PathVariable Long rentalId, @Valid @RequestBody(required = false) CreateReturnRequest input) {
        return returns.apply(member.memberId(), rentalId, input == null ? null : input.memberMessage());
    }

    @Operation(summary = "본인 대여 상세 및 반납 이력")
    @GetMapping("/{rentalId}")
    public RentalDetailResponse detail(
            @Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedMember member,
            @PathVariable Long rentalId) {
        return queries.memberDetail(member.memberId(), rentalId);
    }
}
