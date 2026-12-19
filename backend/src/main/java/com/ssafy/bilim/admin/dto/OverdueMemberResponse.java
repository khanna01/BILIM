package com.ssafy.bilim.admin.dto;

import java.time.LocalDateTime;

public record OverdueMemberResponse(Long memberId, String memberName, String email,
                                    long overdueCount, LocalDateTime earliestDueAt) {}
