package com.ssafy.bilim.rental.service;

import com.ssafy.bilim.item.domain.Item;
import com.ssafy.bilim.item.mapper.ItemMapper;
import com.ssafy.bilim.member.domain.Member;
import com.ssafy.bilim.member.mapper.MemberMapper;
import com.ssafy.bilim.rental.domain.Rental;
import com.ssafy.bilim.rental.dto.CreateRentalRequest;
import com.ssafy.bilim.rental.mapper.RentalMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class RentalService {

    private final MemberMapper memberMapper;
    private final RentalValidator rentalValidator;
    private final RentalMapper rentalMapper;
    private final ItemMapper itemMapper;

    @Transactional
    public void createRental(Long memberId, CreateRentalRequest request) {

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
//        Rental rental = new Rental();
        // 7. 대여 기록 저장

        // 8. 물품 상태 변경

        // 9. 물품 상태 변경 이력 저장
    }
}
