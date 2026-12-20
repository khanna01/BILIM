package com.ssafy.bilim.item.controller;

import com.ssafy.bilim.item.dto.ChangeAvailableFromRequest;
import com.ssafy.bilim.item.dto.ItemResponse;
import com.ssafy.bilim.item.service.ItemOpenTimeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// 시각 오픈 물품의 오픈 시각. 대기열 접수가 생기기 전까지만 바꿀 수 있다.
@Tag(name = "물품 (관리자)")
@RestController
@RequestMapping("/api/v1/admin/items/{id}/available-from")
@RequiredArgsConstructor
public class AdminItemOpenTimeController {

    private final ItemOpenTimeService itemOpenTimeService;

    @Operation(summary = "물품 오픈 시각 지정·변경")
    @PutMapping
    public ItemResponse change(@PathVariable Long id, @Valid @RequestBody ChangeAvailableFromRequest request) {
        return itemOpenTimeService.change(id, request.availableFrom());
    }

    @Operation(summary = "물품 오픈 시각 해제 (일반 물품으로 되돌림)")
    @DeleteMapping
    public ItemResponse clear(@PathVariable Long id) {
        return itemOpenTimeService.change(id, null);
    }
}
