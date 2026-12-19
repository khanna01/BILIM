package com.ssafy.bilim.global.dto;

import java.util.List;

// 목록 응답의 공통 형식 (C17 제안). total은 모든 페이지를 합친 건수이다.
public record PageResponse<T>(List<T> items, int page, int size, long total) {
    public static <T> PageResponse<T> of(List<T> items, PageQuery query, long total) {
        return new PageResponse<>(items, query.page(), query.size(), total);
    }
}
