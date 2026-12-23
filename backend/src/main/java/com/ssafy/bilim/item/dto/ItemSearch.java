package com.ssafy.bilim.item.dto;

import com.ssafy.bilim.item.domain.ItemStatus;

// 물품 목록의 검색 조건. 값이 null인 조건은 적용하지 않는다.
// visibleOnly: true면 회원용(분실·폐기 제외), false면 관리자용(전체 상태)
public record ItemSearch(String keyword, String categoryName, ItemStatus status, boolean visibleOnly, boolean byName, String locale) {
    public ItemSearch(String keyword, String categoryName, ItemStatus status, boolean visibleOnly, boolean byName) {
        this(keyword, categoryName, status, visibleOnly, byName, null);
    }

    public ItemSearch(String keyword, String categoryName, ItemStatus status, boolean visibleOnly) {
        this(keyword, categoryName, status, visibleOnly, false);
    }

    public ItemSearch {
        keyword = blankToNull(keyword);
        categoryName = blankToNull(categoryName);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
