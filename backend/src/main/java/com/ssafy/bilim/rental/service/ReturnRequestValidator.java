package com.ssafy.bilim.rental.service;

import com.ssafy.bilim.global.exception.BusinessException;
import com.ssafy.bilim.global.exception.ErrorCode;
import com.ssafy.bilim.member.domain.MemberRole;
import com.ssafy.bilim.member.domain.MemberStatus;
import com.ssafy.bilim.member.mapper.MemberMapper;
import com.ssafy.bilim.rental.domain.Rental;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ReturnRequestValidator {
    private final MemberMapper members;

    public Rental requireRental(Rental rental) {
        if (rental == null) throw new BusinessException(ErrorCode.RENTAL_NOT_FOUND);
        return rental;
    }

    public void requireOwner(Rental rental, Long memberId) {
        if (!rental.getMemberId().equals(memberId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
    }

    public void requireAdmin(Long adminId) {
        var admin = members.findById(adminId);
        if (admin == null || admin.getRole() != MemberRole.ADMIN || admin.getStatus() != MemberStatus.ACTIVE) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
    }
}
