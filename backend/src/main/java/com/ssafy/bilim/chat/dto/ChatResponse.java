package com.ssafy.bilim.chat.dto;

import java.util.List;

// answer: AI가 쓴 글. 화면에는 HTML이 아니라 글자로만 출력
// items: 추천 물품. 서버가 DB에서 대여 가능한지 다시 확인한 것만 들어 있음
// itemsExcluded: 추천한 물품 중 답하는 사이 빌릴 수 없게 되어 뺀 것이 있으면 true
public record ChatResponse(
        String answer,
        List<Item> items,
        boolean itemsExcluded,
        int remainingToday
) {
    public record Item(Long id, String name, String categoryName) {
    }
}
