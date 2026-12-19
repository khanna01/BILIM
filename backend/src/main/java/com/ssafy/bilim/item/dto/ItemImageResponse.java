package com.ssafy.bilim.item.dto;

import com.ssafy.bilim.item.domain.ItemImage;

public record ItemImageResponse(
        Long id,
        int position,
        String url
) {
    // ItemImageController의 조회 경로
    private static final String IMAGE_PATH = "/api/v1/item-images/";

    public static ItemImageResponse from(ItemImage image) {
        return of(image.getId(), image.getPosition(), image.getStorageKey());
    }

    public static ItemImageResponse of(Long id, int position, String storageKey) {
        return new ItemImageResponse(id, position, IMAGE_PATH + storageKey);
    }
}
