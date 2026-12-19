package com.ssafy.bilim.member.dto;

import com.ssafy.bilim.member.domain.MemberRole;
import com.ssafy.bilim.member.domain.MemberStatus;

import java.time.LocalDateTime;

// 관리자용 회원 정보. 연체 건수는 미반납 건수에 포함되므로 두 수를 더하지 않는다.
public record AdminMemberResponse(Long id, String email, String name, MemberRole role, MemberStatus status,
                                  LocalDateTime createdAt, LocalDateTime withdrawnAt,
                                  int unreturnedRentalCount, int overdueRentalCount) {}
