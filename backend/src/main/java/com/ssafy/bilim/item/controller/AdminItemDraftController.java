package com.ssafy.bilim.item.controller;

import com.ssafy.bilim.item.dto.ItemDraftResponse;
import com.ssafy.bilim.item.service.ItemDraftService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@Tag(name = "물품 AI 초안 (관리자)")
@RestController
@RequestMapping("/api/v1/admin/items/draft")
@RequiredArgsConstructor
public class AdminItemDraftController {

    private final ItemDraftService itemDraftService;

    // 사진으로 등록 초안 만들기 (저장하지 않음)
    @Operation(summary = "사진으로 물품 등록 초안 만들기")
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ItemDraftResponse createDraft(@RequestPart("file") MultipartFile file) {
        return itemDraftService.createDraft(file);
    }
}
