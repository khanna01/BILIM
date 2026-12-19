package com.ssafy.bilim.admin.dto;

// 관리자 대여 목록의 검색 조건. 값이 null인 조건은 적용하지 않는다.
public record AdminRentalSearch(String keyword, RentalProgress progress, Long itemId, Long memberId) {
    public AdminRentalSearch {
        keyword = keyword == null || keyword.isBlank() ? null : keyword.strip();
    }
}
