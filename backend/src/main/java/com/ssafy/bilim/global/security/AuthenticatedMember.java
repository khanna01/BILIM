package com.ssafy.bilim.global.security;

import com.ssafy.bilim.member.domain.MemberRole;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

// 인증된 사용자 객체
@Getter
@AllArgsConstructor
public class AuthenticatedMember {
    private final Long memberId;
    private final Long sessionId;
    private final MemberRole role;
}
