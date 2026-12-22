package com.ssafy.bilim.item.controller;


import com.ssafy.bilim.global.dto.PageQuery;
import com.ssafy.bilim.global.dto.PageResponse;
import com.ssafy.bilim.global.security.AuthenticatedMember;
import com.ssafy.bilim.item.domain.ItemStatus;
import com.ssafy.bilim.item.dto.ItemStatusHistoryResponse;
import com.ssafy.bilim.item.dto.ChangeItemStatusRequest;
import com.ssafy.bilim.item.dto.CreateItemRequest;
import com.ssafy.bilim.item.dto.DisposeItemRequest;
import com.ssafy.bilim.item.dto.ItemResponse;
import com.ssafy.bilim.item.dto.UpdateItemRequest;
import com.ssafy.bilim.item.service.ItemService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "물품 (관리자)")
@RestController
@RequestMapping("/api/v1/admin/items")
@RequiredArgsConstructor
public class AdminItemController {

    private final ItemService itemService;

    // 물품 등록 (관리자용)
    @Operation(summary = "물품 등록")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ItemResponse register(@Valid @RequestBody CreateItemRequest request,
                                 @AuthenticationPrincipal AuthenticatedMember member) {
        return itemService.register(request, member.memberId());
    }

    // 물품 목록 조회 (관리자용)
    @Operation(summary = "물품 목록 조회 (관리자)")
    @GetMapping
    public PageResponse<ItemResponse> getItems(@RequestParam(required = false) String keyword,
                                               @RequestParam(required = false) String categoryName,
                                               @RequestParam(required = false) ItemStatus status,
                                               @RequestParam(defaultValue = "1") int page,
                                               @RequestParam(defaultValue = "20") int size) {
        return itemService.getItemsForAdmin(keyword, categoryName, status, new PageQuery(page, size));
    }

    // 물품 상세 조회 (관리자용)
    @Operation(summary = "물품 상세 조회 (관리자)")
    @GetMapping("/{id}")
    public ItemResponse getItem(@PathVariable Long id) {
        return itemService.getItemForAdmin(id);
    }

    @Operation(summary = "물품 상태 이력 조회 (관리자)")
    @GetMapping("/{id}/status-history")
    public PageResponse<ItemStatusHistoryResponse> getStatusHistory(
            @PathVariable Long id, @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return itemService.getStatusHistory(id, new PageQuery(page, size));
    }

    // 물품 정보 수정
    @Operation(summary = "물품 정보 수정")
    @PutMapping("/{id}")
    public ItemResponse update(@PathVariable Long id,
                               @Valid @RequestBody UpdateItemRequest request) {
        return itemService.update(id, request);
    }

    // 물품 상태 변경 (수리·분실)
    @Operation(summary = "물품 상태 변경 (수리·분실)")
    @PatchMapping("/{id}/status")
    public ItemResponse changeStatus(@PathVariable Long id,
                                     @Valid @RequestBody ChangeItemStatusRequest request,
                                     @AuthenticationPrincipal AuthenticatedMember member) {
        return itemService.changeStatus(id, request, member.memberId());
    }

    // 물품 폐기
    @Operation(summary = "물품 폐기")
    @PostMapping("/{id}/dispose")
    public ItemResponse dispose(@PathVariable Long id,
                                @Valid @RequestBody DisposeItemRequest request,
                                @AuthenticationPrincipal AuthenticatedMember member) {
        return itemService.dispose(id, request, member.memberId());
    }
}
