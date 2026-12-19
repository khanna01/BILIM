package com.ssafy.bilim.item.controller;

import com.ssafy.bilim.item.service.ItemImageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// 사진 파일 조회. <img src>는 로그인 토큰을 실어 보낼 수 없어 로그인 없이 열리는 경로 (SecurityConfig)
@Tag(name = "물품 사진")
@RestController
@RequestMapping("/api/v1/item-images")
@RequiredArgsConstructor
public class ItemImageController {

    private final ItemImageService itemImageService;

    @Operation(summary = "물품 사진 파일 조회")
    @GetMapping("/{storageKey}")
    public ResponseEntity<Resource> getImage(@PathVariable String storageKey) {
        ItemImageService.ImageContent image = itemImageService.getContent(storageKey);

        // 교체하면 주소가 새로 바뀌므로 브라우저가 오래 보관해도 옛 사진이 보이지 않음
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(image.mimeType()))
                .cacheControl(CacheControl.maxAge(Duration.ofDays(7)))
                .body(image.resource());
    }
}
