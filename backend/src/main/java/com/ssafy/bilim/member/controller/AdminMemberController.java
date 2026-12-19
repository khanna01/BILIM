package com.ssafy.bilim.member.controller;

import com.ssafy.bilim.global.dto.PageQuery;
import com.ssafy.bilim.global.dto.PageResponse;
import com.ssafy.bilim.member.domain.MemberStatus;
import com.ssafy.bilim.member.dto.AdminMemberResponse;
import com.ssafy.bilim.member.dto.AdminMemberSearch;
import com.ssafy.bilim.member.service.AdminMemberQueryService;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/members")
@RequiredArgsConstructor
public class AdminMemberController {

    private final AdminMemberQueryService adminMemberQueryService;

    @Operation(summary = "회원 목록 조회 (관리자)", description = "keyword는 이름과 이메일에서 찾습니다.")
    @GetMapping
    public PageResponse<AdminMemberResponse> getMembers(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) MemberStatus status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        return adminMemberQueryService.getMembers(new AdminMemberSearch(keyword, status), new PageQuery(page, size));
    }

    @Operation(summary = "회원 상세 조회 (관리자)",
            description = "대여 목록은 GET /api/v1/admin/rentals에 memberId를 넣어 조회합니다.")
    @GetMapping("/{memberId}")
    public AdminMemberResponse getMember(@PathVariable Long memberId) {
        return adminMemberQueryService.getMember(memberId);
    }
}
