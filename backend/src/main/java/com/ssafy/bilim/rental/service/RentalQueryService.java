package com.ssafy.bilim.rental.service;

import com.ssafy.bilim.admin.dto.RentalProgress;
import com.ssafy.bilim.global.dto.PageQuery;
import com.ssafy.bilim.global.dto.PageResponse;
import com.ssafy.bilim.rental.domain.Rental;
import com.ssafy.bilim.rental.domain.ReturnRequestStatus;
import com.ssafy.bilim.rental.dto.AdminRentalDetailResponse;
import com.ssafy.bilim.rental.dto.MyRentalResponse;
import com.ssafy.bilim.rental.dto.RentalDetailResponse;
import com.ssafy.bilim.rental.dto.RentalSummaryResponse;
import com.ssafy.bilim.rental.dto.ReturnHistoryResponse;
import com.ssafy.bilim.rental.mapper.RentalMapper;
import com.ssafy.bilim.rental.mapper.ReturnRequestMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class RentalQueryService {
    private final ReturnRequestMapper requests;
    private final ReturnRequestValidator validator;

    private final RentalMapper rentals;

    public PageResponse<MyRentalResponse> memberRentals(Long memberId, RentalProgress progress, PageQuery page) {
        return memberRentals(memberId, progress, page, null);
    }

    public PageResponse<MyRentalResponse> memberRentals(Long memberId, RentalProgress progress, PageQuery page,
                                                        String locale) {
        var items = rentals.findLocalizedRentals(memberId, progress, page, LocalDateTime.now(ZoneOffset.UTC), locale);
        return PageResponse.of(items, page, rentals.countMyRentals(memberId, progress));
    }

    public RentalSummaryResponse memberSummary(Long memberId) {
        return rentals.summarize(memberId, LocalDateTime.now(ZoneOffset.UTC));
    }

    public RentalDetailResponse memberDetail(Long memberId, Long rentalId) {
        Rental rental = validator.requireRental(requests.findRental(rentalId));
        validator.requireOwner(rental, memberId);
        return detail(rental);
    }

    public AdminRentalDetailResponse adminDetail(Long adminId, Long rentalId) {
        validator.requireAdmin(adminId);
        Rental rental = validator.requireRental(requests.findRental(rentalId));
        return new AdminRentalDetailResponse(rental.getMemberId(), detail(rental), requests.findNotes(rentalId));
    }

    private RentalDetailResponse detail(Rental r) {
        var history = requests.findHistory(r.getId());
        var pending = history.stream().filter(h -> h.status() == ReturnRequestStatus.PENDING)
                .map(ReturnHistoryResponse::requestedAt).findFirst();
        boolean overdue = r.getReturnedAt() == null
                && pending.orElseGet(() -> LocalDateTime.now(ZoneOffset.UTC)).isAfter(r.getDueAt());
        boolean returnedLate = r.getReturnedAt() != null && r.getReturnEffectiveAt().isAfter(r.getDueAt());
        return new RentalDetailResponse(r.getId(), r.getItemId(), r.getItemNameSnapshot(),
                r.getManagementCodeSnapshot(), r.getRentalDays(), r.getRentedAt(), r.getDueAt(),
                r.getReturnEffectiveAt(), r.getReturnedAt(), history,
                pending.isPresent(), overdue, returnedLate);
    }
}
