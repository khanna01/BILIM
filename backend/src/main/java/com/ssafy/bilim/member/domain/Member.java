package com.ssafy.bilim.member.domain;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;

import java.time.LocalDateTime;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Member {
    private Long id;
    private String email;
    private String passwordHash;
    private String name;
    // 프로필 사진 파일의 저장 이름. 사진이 없으면 null
    private String profileImageKey;
    // ADMIN / MEMBER
    private MemberRole role;
    // ACTIVE / SUSPENDED / WITHDRAWN
    private MemberStatus status;
    // 탈퇴 처리 시각
    private LocalDateTime withdrawnAt;
    // 생성 시각
    private LocalDateTime createdAt;
    // 마지막 업데이트 시각
    private LocalDateTime updatedAt;

    // 회원가입시 사용하는 생성자
    public Member(String name, String email, String passwordHash) {
        this.name = name;
        this.email = email;
        this.passwordHash = passwordHash;
        this.role = MemberRole.MEMBER;
        this.status = MemberStatus.ACTIVE;
    }
}