package com.ssafy.bilim.item.controller;

import com.ssafy.bilim.item.domain.ItemStatus;
import com.ssafy.bilim.item.dto.ItemResponse;
import com.ssafy.bilim.item.service.ItemService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "물품")
@RestController
@RequestMapping("/api/v1/items")
@RequiredArgsConstructor
public class ItemController {

    private final ItemService itemService;

    // 물품 목록 조회 (회원용)
    @Operation(summary = "물품 목록 조회")
    @GetMapping
    public List<ItemResponse> getItems(@RequestParam(required = false) String keyword,
                                       @RequestParam(required = false) String categoryName,
                                       @RequestParam(required = false) ItemStatus status) {
        return itemService.getItems(keyword, categoryName, status);
    }

    // 물품 상세 조회 (회원용)
    @Operation(summary = "물품 상세 조회")
    @GetMapping("/{id}")
    public ItemResponse getItem(@PathVariable Long id) {
        return itemService.getItem(id);
    }
}
