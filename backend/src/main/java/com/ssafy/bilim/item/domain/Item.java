package com.ssafy.bilim.item.domain;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Item {
    private Long id;
    @lombok.Setter
    private String sourceLocale = "ko";
    private long sourceVersion = 1;
    private String translatedName;
    private String translatedDescription;
    private boolean manual;
    private String name;
    private String categoryName;
    private String description;
    private String managementCode;
    private ItemStatus status;
    // 시각 오픈 시각(UTC). null이면 즉시 대여, 값이 있으면 그 시각부터 대기열로만 대여
    private LocalDateTime availableFrom;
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
