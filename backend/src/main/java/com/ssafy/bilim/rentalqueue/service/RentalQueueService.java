package com.ssafy.bilim.rentalqueue.service;

import com.ssafy.bilim.global.exception.BusinessException;
import com.ssafy.bilim.global.exception.ErrorCode;
import com.ssafy.bilim.item.domain.Item;
import com.ssafy.bilim.item.mapper.ItemMapper;
import com.ssafy.bilim.member.domain.Member;
import com.ssafy.bilim.member.mapper.MemberMapper;
import com.ssafy.bilim.rental.dto.CreateRentalRequest;
import com.ssafy.bilim.rental.service.RentalValidator;
import com.ssafy.bilim.rentalqueue.dto.RentalQueueResponse;
import com.ssafy.bilim.rentalqueue.mapper.RentalQueueMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;

// 시각 오픈 물품의 대기열 접수와 결과 조회
@Service
@RequiredArgsConstructor
public class RentalQueueService {

    private final MemberMapper memberMapper;
    private final ItemMapper itemMapper;
    private final RentalValidator rentalValidator;
    private final RentalQueueValidator rentalQueueValidator;
    private final RentalQueueMapper rentalQueueMapper;

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public RentalQueueResponse apply(Long memberId, CreateRentalRequest request) {
        Long itemId = request.itemId();

        // 1. 회원 잠금과 자격 확인
        Member member = memberMapper.findByIdForUpdate(memberId);
        rentalQueueValidator.validateApplicant(member);

        // 2. 물품 잠금. 이 잠금 안에서 접수 번호가 매겨지므로 번호 순서가 접수 순서가 된다.
        Item item = itemMapper.findByIdForUpdate(itemId);
        if (item == null) {
            throw new BusinessException(ErrorCode.ITEM_NOT_FOUND);
        }
        if (item.getAvailableFrom() == null) {
            throw new BusinessException(ErrorCode.QUEUE_NOT_USED);
        }

        // 3. 잠금을 기다린 시간이 있으므로 기준 시각은 잠근 뒤에 정한다.
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.MICROS);
        if (now.isBefore(item.getAvailableFrom())) {
            throw new BusinessException(ErrorCode.ITEM_NOT_OPEN_YET);
        }

        // 4. 이미 기다리는 회원이 다시 누르면 새로 만들지 않고 기존 접수를 돌려준다.
        if (!rentalQueueMapper.existsWaiting(itemId, memberId)) {
            rentalValidator.validateItem(item);
            if (rentalQueueMapper.insert(itemId, memberId, request.rentalDays(), now) != 1) {
                throw new IllegalStateException("대기열 접수에 실패했습니다.");
            }
        }
        return rentalQueueMapper.findLatest(itemId, memberId);
    }

    @Transactional(readOnly = true)
    public RentalQueueResponse getMine(Long memberId, Long itemId) {
        RentalQueueResponse entry = rentalQueueMapper.findLatest(itemId, memberId);
        if (entry == null) {
            throw new BusinessException(ErrorCode.QUEUE_ENTRY_NOT_FOUND);
        }
        return entry;
    }
}
