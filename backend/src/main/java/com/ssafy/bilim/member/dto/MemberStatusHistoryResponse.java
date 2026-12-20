package com.ssafy.bilim.member.dto;

import com.ssafy.bilim.member.domain.MemberStatus;

import java.time.LocalDateTime;

// 관리자용 회원 상태 이력. reason은 관리자 내부 사유라 회원 응답에 넣지 않는다.
public record MemberStatusHistoryResponse(Long id, MemberStatus fromStatus, MemberStatus toStatus, String reason,
                                          String actorName, LocalDateTime createdAt) {}
