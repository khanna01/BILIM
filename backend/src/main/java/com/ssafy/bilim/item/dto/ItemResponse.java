package com.ssafy.bilim.item.dto;

import com.ssafy.bilim.item.domain.Item;
import com.ssafy.bilim.item.domain.ItemStatus;

public record ItemResponse(
        Long id,
        String name,
        String categoryName,
        String description,
        String managementCode,
        ItemStatus status
) {
    public static ItemResponse from(Item item) {
        return new ItemResponse(
                item.getId(),
                item.getName(),
                item.getCategoryName(),
                item.getDescription(),
                item.getManagementCode(),
                item.getStatus()
        );
    }
}
