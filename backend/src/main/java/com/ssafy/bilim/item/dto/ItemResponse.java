package com.ssafy.bilim.item.dto;

import com.ssafy.bilim.item.domain.Item;
import com.ssafy.bilim.item.domain.ItemStatus;
import java.time.LocalDateTime;
import java.util.List;

public record ItemResponse(
        Long id,
        String name,
        String categoryName,
        String description,
        String managementCode,
        ItemStatus status,
        LocalDateTime availableFrom,
        List<ItemImageResponse> images,
        String sourceLocale,
        long sourceVersion,
        Original original,
        boolean manual
) {
    public record Original(String name, String description) {}

    public static ItemResponse from(Item item, List<ItemImageResponse> images) {
        boolean translated = item.getTranslatedName() != null;
        return new ItemResponse(
                item.getId(),
                translated ? item.getTranslatedName() : item.getName(),
                item.getCategoryName(),
                translated ? item.getTranslatedDescription() : item.getDescription(),
                item.getManagementCode(),
                item.getStatus(),
                item.getAvailableFrom(),
                images, item.getSourceLocale(), item.getSourceVersion(),
                translated ? new Original(item.getName(), item.getDescription()) : null,
                item.isManual()
        );
    }
}
