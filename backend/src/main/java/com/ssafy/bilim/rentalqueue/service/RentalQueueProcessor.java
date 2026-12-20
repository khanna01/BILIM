package com.ssafy.bilim.rentalqueue.service;

import com.ssafy.bilim.global.exception.BusinessException;
import com.ssafy.bilim.item.domain.Item;
import com.ssafy.bilim.item.mapper.ItemMapper;
import com.ssafy.bilim.member.domain.Member;
import com.ssafy.bilim.member.mapper.MemberMapper;
import com.ssafy.bilim.rental.service.RentalService;
import com.ssafy.bilim.rental.service.RentalValidator;
import com.ssafy.bilim.rentalqueue.domain.RentalQueueEntry;
import com.ssafy.bilim.rentalqueue.mapper.RentalQueueMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;

// 대기열의 접수 한 건을 한 트랜잭션으로 처리한다. 도중에 멈추면 모두 롤백되어 접수가 WAITING으로 남는다.
@Service
@RequiredArgsConstructor
public class RentalQueueProcessor {

    private static final String RENTAL_CREATED = "RENTAL_CREATED";
    private static final String ITEM_ALREADY_RENTED = "ITEM_ALREADY_RENTED";

    private final MemberMapper memberMapper;
    private final ItemMapper itemMapper;
    private final RentalValidator rentalValidator;
    private final RentalQueueValidator rentalQueueValidator;
    private final RentalQueueMapper rentalQueueMapper;
    private final RentalService rentalService;

    // 이 물품에 처리할 접수가 더 있을 수 있으면 true
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public boolean processNext(Long itemId) {
        // 1. 가장 먼저 접수한 회원을 찾는다. 잠금 순서(회원 → 물품 → 대기열)를 지키려고 여기서는 잠그지 않는다.
        RentalQueueEntry entry = rentalQueueMapper.findFirstWaiting(itemId);
        if (entry == null) {
            return false;
        }
        Member member = memberMapper.findByIdForUpdate(entry.memberId());
        Item item = itemMapper.findByIdForUpdate(itemId);

        // 2. 잠금을 기다리는 동안 탈퇴했거나 다른 작업자가 처리했으면 다시 고른다.
        if (!entry.equals(rentalQueueMapper.findFirstWaiting(itemId))) {
            return true;
        }
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.MICROS);

        // 3. 접수 뒤 수리·분실로 바뀐 물품이면 남은 접수를 모두 끝낸다.
        try {
            rentalValidator.validateItem(item);
        } catch (BusinessException e) {
            failAllWaiting(itemId, e.getErrorCode().name(), now);
            return false;
        }

        // 4. 회원이 자격을 잃었으면 이 접수만 실패시키고 다음 접수로 넘어간다.
        try {
            rentalQueueValidator.validateApplicant(member);
        } catch (BusinessException e) {
            requireOne(rentalQueueMapper.fail(List.of(entry.id()), e.getErrorCode().name(), now));
            return true;
        }

        // 5. 대여 생성, 성공 기록, 남은 접수 종료를 함께 확정한다.
        // 남은 접수를 끝내지 않으면 물품이 반납된 뒤 지난 접수가 되살아나 대여된다.
        Long rentalId = rentalService.createQueuedRental(entry.memberId(), item, entry.rentalDays(), now);
        requireOne(rentalQueueMapper.succeed(entry.id(), rentalId, RENTAL_CREATED, now));
        failAllWaiting(itemId, ITEM_ALREADY_RENTED, now);
        return false;
    }

    // 읽은 뒤 탈퇴한 회원의 접수는 이미 끝나 있으므로 바뀐 건수는 확인하지 않는다.
    private void failAllWaiting(Long itemId, String resultCode, LocalDateTime now) {
        List<Long> ids = rentalQueueMapper.findWaitingIds(itemId);
        if (!ids.isEmpty()) {
            rentalQueueMapper.fail(ids, resultCode, now);
        }
    }

    private void requireOne(int affected) {
        if (affected != 1) {
            throw new IllegalStateException("대기열 처리 결과를 저장하지 못했습니다.");
        }
    }
}
