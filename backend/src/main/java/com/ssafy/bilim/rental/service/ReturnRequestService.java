package com.ssafy.bilim.rental.service;

import com.ssafy.bilim.global.exception.BusinessException;
import com.ssafy.bilim.global.exception.ErrorCode;
import com.ssafy.bilim.item.domain.ItemStatus;
import com.ssafy.bilim.item.mapper.ItemMapper;
import com.ssafy.bilim.member.domain.MemberRole;
import com.ssafy.bilim.member.domain.MemberStatus;
import com.ssafy.bilim.member.mapper.MemberMapper;
import com.ssafy.bilim.rental.domain.Rental;
import com.ssafy.bilim.rental.domain.ReturnRequest;
import com.ssafy.bilim.rental.domain.ReturnRequestStatus;
import com.ssafy.bilim.rental.dto.CompleteReturnRequest;
import com.ssafy.bilim.rental.dto.CompleteReturnResponse;
import com.ssafy.bilim.rental.dto.ReturnRequestResponse;
import com.ssafy.bilim.rental.mapper.ReturnRequestMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;

@Service
@RequiredArgsConstructor
@Transactional(isolation = Isolation.READ_COMMITTED)
public class ReturnRequestService {
    private final MemberMapper members;
    private final ItemMapper items;
    private final ReturnRequestMapper requests;
    private final ReturnRequestValidator validator;

    public ReturnRequestResponse apply(Long memberId, Long rentalId, String message) {
        if (memberId == null) throw new BusinessException(ErrorCode.FORBIDDEN);
        Rental rental = lockActiveRental(rentalId, memberId);
        if (requests.hasPending(rentalId)) {
            throw new BusinessException(ErrorCode.RETURN_PENDING);
        }
        var request = new ReturnRequest(rentalId, message, now());
        try {
            requireOne(requests.insertRequest(request));
        } catch (DuplicateKeyException e) {
            throw translate(e, "uq_request_pending", ErrorCode.RETURN_PENDING);
        }
        return new ReturnRequestResponse(request.getId(), rentalId, ReturnRequestStatus.PENDING,
                request.getRequestedAt(), rental.getItemNameSnapshot(), rental.getManagementCodeSnapshot());
    }

    // 사전 조회는 잠금 대상 식별용이다. 대여자 → 물품 → 대여 순으로 잠근 뒤 다시 검증한다.
    private Rental lockActiveRental(Long rentalId, Long applicantId) {
        Rental target = validator.requireRental(requests.findRental(rentalId));
        if (applicantId != null) {
            validator.requireOwner(target, applicantId);
        }
        var borrower = members.findByIdForUpdate(target.getMemberId());
        if (borrower == null || borrower.getRole() != MemberRole.MEMBER
                || borrower.getStatus() == MemberStatus.WITHDRAWN) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        var item = items.findByIdForUpdate(target.getItemId());
        Rental locked = validator.requireRental(requests.lockRental(rentalId));
        if (item == null || item.getStatus() != ItemStatus.RENTED || locked.getReturnedAt() != null
                || !target.getMemberId().equals(locked.getMemberId())
                || !target.getItemId().equals(locked.getItemId())) {
            throw new BusinessException(ErrorCode.RETURN_CONFLICT);
        }
        return locked;
    }

    public void cancel(Long memberId, Long rentalId, Long requestId) {
        if (memberId == null) throw new BusinessException(ErrorCode.FORBIDDEN);
        lockActiveRental(rentalId, memberId);
        // 대여와 신청 번호를 함께 확인해 재신청 후 도착한 이전 취소 요청을 거절한다.
        requireOne(requests.cancel(requestId, rentalId, memberId, now()));
    }

    public CompleteReturnResponse complete(Long adminId, Long requestId, CompleteReturnRequest input) {
        validator.requireAdmin(adminId);
        if (input.itemStatus() != ItemStatus.AVAILABLE && input.itemStatus() != ItemStatus.REPAIR) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }
        Long rentalId = requests.findRentalId(requestId);
        if (rentalId == null) {
            throw new BusinessException(ErrorCode.RETURN_NOT_FOUND);
        }
        Rental rental = lockActiveRental(rentalId, null);
        LocalDateTime effectiveAt = requests.lockPending(requestId, rentalId);
        if (effectiveAt == null) {
            throw new BusinessException(ErrorCode.RETURN_CONFLICT);
        }
        LocalDateTime completedAt = now();
        try {
            requireOne(requests.complete(requestId, rentalId, adminId, completedAt));
        } catch (DuplicateKeyException e) {
            throw translate(e, "uq_request_completed", ErrorCode.RETURN_CONFLICT);
        }
        requireOne(requests.closeRental(rentalId, effectiveAt, completedAt));
        requireOne(items.updateStatus(rental.getItemId(), ItemStatus.RENTED, input.itemStatus()));
        requireOne(requests.insertHistory(rental, input, adminId, completedAt));
        if (input.adminNote() != null && !input.adminNote().isBlank()) {
            requireOne(requests.insertNote(requestId, adminId, input.adminNote(), completedAt));
        }
        return new CompleteReturnResponse(requestId, rentalId, ReturnRequestStatus.COMPLETED,
                input.itemStatus(), effectiveAt, completedAt);
    }

    private LocalDateTime now() {
        return LocalDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.MICROS);
    }

    private void requireOne(int affected) {
        if (affected != 1) {
            throw new BusinessException(ErrorCode.RETURN_CONFLICT);
        }
    }

    private RuntimeException translate(DuplicateKeyException e, String key, ErrorCode code) {
        String message = e.getMostSpecificCause().getMessage();
        return message != null && message.contains(key) ? new BusinessException(code) : e;
    }
}
