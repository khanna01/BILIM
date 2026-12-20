package com.ssafy.bilim.member.service;

import com.ssafy.bilim.global.dto.PageQuery;
import com.ssafy.bilim.global.dto.PageResponse;
import com.ssafy.bilim.global.exception.BusinessException;
import com.ssafy.bilim.global.exception.ErrorCode;
import com.ssafy.bilim.member.dto.AdminMemberDetailResponse;
import com.ssafy.bilim.member.dto.AdminMemberResponse;
import com.ssafy.bilim.member.dto.AdminMemberSearch;
import com.ssafy.bilim.member.mapper.AdminMemberMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;

// 목록과 전체 건수를 같은 시점의 데이터로 읽기 위해 REPEATABLE_READ를 사용한다.
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class AdminMemberQueryService {

    private final AdminMemberMapper adminMemberMapper;

    public PageResponse<AdminMemberResponse> getMembers(AdminMemberSearch search, PageQuery page) {
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        return PageResponse.of(adminMemberMapper.findMembers(search, now, page), page,
                adminMemberMapper.countMembers(search));
    }

    public AdminMemberDetailResponse getMember(Long memberId) {
        AdminMemberResponse member = adminMemberMapper.findMember(memberId, LocalDateTime.now(ZoneOffset.UTC));
        if (member == null) {
            throw new BusinessException(ErrorCode.MEMBER_NOT_FOUND);
        }
        return AdminMemberDetailResponse.of(member, adminMemberMapper.findStatusHistory(memberId));
    }
}
