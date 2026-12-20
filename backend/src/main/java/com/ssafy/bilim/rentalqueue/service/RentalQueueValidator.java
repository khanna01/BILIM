package com.ssafy.bilim.rentalqueue.service;

import com.ssafy.bilim.global.exception.BusinessException;
import com.ssafy.bilim.global.exception.ErrorCode;
import com.ssafy.bilim.member.domain.Member;
import com.ssafy.bilim.rental.service.RentalValidator;
import com.ssafy.bilim.rentalqueue.mapper.RentalQueueMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class RentalQueueValidator {

    private final RentalValidator rentalValidator;
    private final RentalQueueMapper rentalQueueMapper;

    // 접수할 때와 처리할 때 모두 회원 행을 잠근 뒤 검사한다.
    // 여러 시각 오픈 물품에 동시에 접수해도 처리가 회원별로 한 건씩 이어져 하나만 성공한다.
    public void validateApplicant(Member member) {
        rentalValidator.validateMember(member);
        rentalValidator.validateOverdue(member.getId());

        if (rentalQueueMapper.existsUnreturnedQueuedRental(member.getId())) {
            throw new BusinessException(ErrorCode.QUEUED_RENTAL_EXISTS);
        }
    }
}
