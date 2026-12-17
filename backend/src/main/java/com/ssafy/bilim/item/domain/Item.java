package com.ssafy.bilim.item.domain;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Item {
    private Long id;
    private String name;
    private String categoryName;
    private String description;
    private String managementCode;
    private ItemStatus status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public Item(String name, String categoryName, String description, String managementCode, ItemStatus status) {
        this.name = name;
        this.categoryName = categoryName;
        this.description = description;
        this.managementCode = managementCode;
        this.status = status;
    }
}
