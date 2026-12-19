package com.ssafy.bilim.rental.service;

import com.ssafy.bilim.global.exception.BusinessException;
import com.ssafy.bilim.global.exception.ErrorCode;
import com.ssafy.bilim.item.domain.Item;
import com.ssafy.bilim.item.domain.ItemStatus;
import com.ssafy.bilim.item.mapper.ItemMapper;
import com.ssafy.bilim.member.domain.Member;
import com.ssafy.bilim.member.mapper.MemberMapper;
import com.ssafy.bilim.rental.domain.Rental;
import com.ssafy.bilim.rental.dto.CreateRentalRequest;
import com.ssafy.bilim.rental.dto.CreateRentalResponse;
import com.ssafy.bilim.rental.mapper.RentalMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;

@Service
@RequiredArgsConstructor
public class RentalService {

    private final MemberMapper memberMapper;
    private final RentalValidator rentalValidator;
    private final RentalMapper rentalMapper;
    private final ItemMapper itemMapper;

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public CreateRentalResponse createRental(Long memberId, CreateRentalRequest request) {
        // 1. 회원 잠금 조회
        Member member = memberMapper.findByIdForUpdate(memberId);

        // 2. 회원 검증
        rentalValidator.validateMember(member);

        // 3. 연체 검증
        rentalValidator.validateOverdue(memberId);

        // 4. 물품 잠금 조회
        Item item = itemMapper.findByIdForUpdate(request.itemId());

        // 5. 물품 검증
        rentalValidator.validateItem(item);

        // 6. 대여 객체 생성
        LocalDateTime rentedAt = LocalDateTime.now(ZoneOffset.UTC);

        Rental rental = new Rental(
            memberId,
            item.getId(),
            request.rentalDays(),
            item.getName(),
            item.getManagementCode(),
            rentedAt
        );

        // 7. 대여 기록 저장
        try {
            int insertResult = rentalMapper.insertRental(rental);

            if (insertResult != 1 || rental.getId() == null) {
                throw new IllegalStateException("대여 기록 저장에 실패했습니다.");
            }

            // 중복 대여 방지 예외 처리
        } catch (DuplicateKeyException e) {
            String message = e.getMostSpecificCause().getMessage();

            if (message != null && message.contains("uq_rental_active_item")) {
                throw new BusinessException(ErrorCode.ACTIVE_RENTAL_EXISTS);
            }

            throw e;
        }

        // 8. 물품 상태 변경
        ItemStatus fromStatus = ItemStatus.AVAILABLE;
        ItemStatus toStatus = ItemStatus.RENTED;
        int updateResult = itemMapper.updateStatus(item.getId(), fromStatus, toStatus);

        if (updateResult != 1) {
            throw new BusinessException(ErrorCode.ITEM_NOT_AVAILABLE);
        }

        // 9. 물품 상태 변경 이력 저장
        int historyResult = rentalMapper.insertRentalStatusHistory(
            rental, fromStatus, toStatus, "물품 대여"
        );

        if (historyResult != 1) {
            throw new IllegalStateException("물품 상태 변경 이력 저장에 실패했습니다.");
        }

        return new CreateRentalResponse(rental.getId());
    }
}
