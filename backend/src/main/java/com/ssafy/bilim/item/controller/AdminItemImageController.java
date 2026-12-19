package com.ssafy.bilim.item.controller;

import com.ssafy.bilim.item.dto.ItemImageResponse;
import com.ssafy.bilim.item.service.ItemImageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@Tag(name = "물품 사진 (관리자)")
@RestController
@RequestMapping("/api/v1/admin/items/{itemId}/images")
@RequiredArgsConstructor
public class AdminItemImageController {

    private final ItemImageService itemImageService;

    // 사진 추가 (한 번에 1~5장)
    @Operation(summary = "물품 사진 추가")
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public List<ItemImageResponse> upload(@PathVariable Long itemId,
                                          @RequestPart("files") List<MultipartFile> files) {
        return itemImageService.upload(itemId, files);
    }

    // 사진 교체
    @Operation(summary = "물품 사진 교체")
    @PutMapping(value = "/{imageId}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ItemImageResponse replace(@PathVariable Long itemId,
                                     @PathVariable Long imageId,
                                     @RequestPart("file") MultipartFile file) {
        return itemImageService.replace(itemId, imageId, file);
    }

    // 사진 삭제
    @Operation(summary = "물품 사진 삭제")
    @DeleteMapping("/{imageId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long itemId, @PathVariable Long imageId) {
        itemImageService.delete(itemId, imageId);
    }
}
