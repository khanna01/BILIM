package com.ssafy.bilim.item.dto;

import com.ssafy.bilim.item.domain.Item;
import com.ssafy.bilim.item.domain.ItemStatus;
import java.util.List;

public record ItemResponse(
        Long id,
        String name,
        String categoryName,
        String description,
        String managementCode,
        ItemStatus status,
        List<ItemImageResponse> images
) {
    public static ItemResponse from(Item item, List<ItemImageResponse> images) {
        return new ItemResponse(
                item.getId(),
                item.getName(),
                item.getCategoryName(),
                item.getDescription(),
                item.getManagementCode(),
                item.getStatus(),
                images
        );
    }
}
