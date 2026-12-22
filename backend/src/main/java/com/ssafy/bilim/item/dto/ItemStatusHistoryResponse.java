package com.ssafy.bilim.item.dto;

import com.ssafy.bilim.item.domain.ItemStatus;
import java.time.LocalDateTime;

// 처리 사유는 관리자 전용이므로 회원용 ItemResponse에 넣지 않는다.
public record ItemStatusHistoryResponse(Long id, ItemStatus fromStatus, ItemStatus toStatus,
                                        String reason, String actorName, LocalDateTime createdAt) {}
