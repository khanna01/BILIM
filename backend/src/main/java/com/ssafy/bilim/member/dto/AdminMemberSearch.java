package com.ssafy.bilim.member.dto;

import com.ssafy.bilim.member.domain.MemberStatus;

// 관리자 회원 목록의 검색 조건. 값이 null인 조건은 적용하지 않는다.
public record AdminMemberSearch(String keyword, MemberStatus status) {
    public AdminMemberSearch {
        keyword = keyword == null || keyword.isBlank() ? null : keyword.strip();
    }
}
