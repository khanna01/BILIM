package com.ssafy.bilim.rental.service;

import com.ssafy.bilim.rental.domain.Rental;
import com.ssafy.bilim.rental.dto.AdminRentalDetailResponse;
import com.ssafy.bilim.rental.dto.RentalDetailResponse;
import com.ssafy.bilim.rental.mapper.ReturnRequestMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class RentalQueryService {
    private final ReturnRequestMapper requests;
    private final ReturnRequestValidator validator;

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
        return new RentalDetailResponse(r.getId(), r.getItemId(), r.getItemNameSnapshot(),
                r.getManagementCodeSnapshot(), r.getRentalDays(), r.getRentedAt(), r.getDueAt(),
                r.getReturnEffectiveAt(), r.getReturnedAt(), requests.findHistory(r.getId()));
    }
}
