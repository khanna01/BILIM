package com.ssafy.bilim.item.dto;

// AI가 만든 등록 초안. 알아내지 못한 값은 null이고, 관리번호는 관리자가 직접 입력하므로 없음
public record ItemDraftResponse(String name, String categoryName, String description) {}
