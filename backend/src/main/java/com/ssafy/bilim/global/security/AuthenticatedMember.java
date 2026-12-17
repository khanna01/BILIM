package com.ssafy.bilim.global.security;

import com.ssafy.bilim.member.domain.MemberRole;

// 인증된 사용자 객체
public record AuthenticatedMember(
        Long memberId,
        Long sessionId,
        MemberRole role
) {
}