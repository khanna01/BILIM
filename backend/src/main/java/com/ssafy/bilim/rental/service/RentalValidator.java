package com.ssafy.bilim.rental.service;

import com.ssafy.bilim.global.exception.BusinessException;
import com.ssafy.bilim.global.exception.ErrorCode;
import com.ssafy.bilim.item.domain.Item;
import com.ssafy.bilim.item.domain.ItemStatus;
import com.ssafy.bilim.member.domain.Member;
import com.ssafy.bilim.member.domain.MemberRole;
import com.ssafy.bilim.member.domain.MemberStatus;
import com.ssafy.bilim.rental.mapper.RentalMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.ZoneOffset;

@Component
@RequiredArgsConstructor
public class RentalValidator {

    private final RentalMapper rentalMapper;

    // 회원의 대여 자격 검증
    public void validateMember(Member member) {
        if (member == null) {
            throw new BusinessException(ErrorCode.INVALID_SESSION);
        }
        // 유효한 회원인가와 관리자가 아닌 멤버인가를 확인
        if (member.getStatus() != MemberStatus.ACTIVE
                || member.getRole() != MemberRole.MEMBER) {
            throw new BusinessException(ErrorCode.MEMBER_NOT_RENTABLE);
        }
    }

    // 실시간 연체 검증
    public void validateOverdue(Long memberId) {
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        // 해당 회원의 대여 기록으로 연체가 존재하는지 확인
        int result = rentalMapper.existsOverdueRental(memberId, now);

        if (result > 0) {
            throw new BusinessException(ErrorCode.OVERDUE_RENTAL_EXISTS);
        }
    }

    // 물품 대여 가능 여부 검증
    public void validateItem(Item item) {
        if (item == null) {
            throw new BusinessException(ErrorCode.ITEM_NOT_FOUND);
        }

        // 대여 가능 상태인가
        if (item.getStatus() != ItemStatus.AVAILABLE) {
            throw new BusinessException(ErrorCode.ITEM_NOT_AVAILABLE);
        }

        int result = rentalMapper.existsActiveRentalByItemId(item.getId());

        if (result > 0) {
            throw new BusinessException(ErrorCode.ACTIVE_RENTAL_EXISTS);
        }
    }
}
