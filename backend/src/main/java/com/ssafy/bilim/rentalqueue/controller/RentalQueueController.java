package com.ssafy.bilim.rentalqueue.controller;

import com.ssafy.bilim.global.security.AuthenticatedMember;
import com.ssafy.bilim.rental.dto.CreateRentalRequest;
import com.ssafy.bilim.rentalqueue.dto.RentalQueueResponse;
import com.ssafy.bilim.rentalqueue.service.RentalQueueService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "시각 오픈 대기열")
@RestController
@RequestMapping("/api/v1/rentals/queue")
@RequiredArgsConstructor
public class RentalQueueController {

    private final RentalQueueService rentalQueueService;

    // 접수만 하고 대여 여부는 작업자가 정하므로 202로 응답한다.
    @Operation(summary = "시각 오픈 물품 대기열 접수")
    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    public RentalQueueResponse apply(
            @Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedMember member,
            @Valid @RequestBody CreateRentalRequest request) {
        return rentalQueueService.apply(member.memberId(), request);
    }

    @Operation(summary = "내 대기열 접수 결과")
    @GetMapping
    public RentalQueueResponse getMine(
            @Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedMember member,
            @RequestParam Long itemId) {
        return rentalQueueService.getMine(member.memberId(), itemId);
    }
}
