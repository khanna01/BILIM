package com.ssafy.bilim.item.controller;

import com.ssafy.bilim.item.dto.CreateItemRequest;
import com.ssafy.bilim.item.dto.ItemResponse;
import com.ssafy.bilim.item.service.ItemService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/items")
@RequiredArgsConstructor
public class ItemController {

    // TODO(#2, #3): 로그인 연결 후 인증된 관리자 id로 교체
    private static final Long TEMP_ACTOR_ID = 1L;

    private final ItemService itemService;

    // 물품 등록
    @Operation(summary = "물품 등록")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ItemResponse register(@Valid @RequestBody CreateItemRequest request) {
        return itemService.register(request, TEMP_ACTOR_ID);
    }

    // 물품 상세 조회 (회원용)
    @Operation(summary = "물품 상세 조회")
    @GetMapping("/{id}")
    public ItemResponse getItem(@PathVariable Long id) {
        return itemService.getItem(id);
    }
}
