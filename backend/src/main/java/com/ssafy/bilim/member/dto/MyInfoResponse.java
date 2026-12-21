package com.ssafy.bilim.member.dto;

import com.ssafy.bilim.member.domain.Member;
import com.ssafy.bilim.member.domain.MemberRole;
import com.ssafy.bilim.member.domain.MemberStatus;

import java.time.LocalDateTime;

// overdue가 true이거나 status가 SUSPENDED이면 새로 대여할 수 없다. 사진이 없으면 profileImageUrl은 null이다.
public record MyInfoResponse(Long id, String email, String name, MemberRole role, MemberStatus status,
                             boolean overdue, boolean hasPassword, String profileImageUrl,
                             LocalDateTime createdAt) {

    // ProfileImageController의 조회 경로
    private static final String IMAGE_PATH = "/api/v1/profile-images/";

    public static MyInfoResponse of(Member member, boolean overdue, boolean hasPassword) {
        String imageKey = member.getProfileImageKey();
        return new MyInfoResponse(member.getId(), member.getEmail(), member.getName(), member.getRole(),
                member.getStatus(), overdue, hasPassword, imageKey == null ? null : IMAGE_PATH + imageKey,
                member.getCreatedAt());
    }
}
