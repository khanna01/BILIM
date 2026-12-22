package com.ssafy.bilim.rental.mapper;

import com.ssafy.bilim.rental.domain.Rental;
import com.ssafy.bilim.rental.domain.ReturnRequest;
import com.ssafy.bilim.rental.dto.AdminRentalDetailResponse.Note;
import com.ssafy.bilim.rental.dto.CompleteReturnRequest;
import com.ssafy.bilim.rental.dto.ReturnHistoryResponse;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface ReturnRequestMapper {
    Rental findRental(Long rentalId);

    Rental lockRental(Long rentalId);

    boolean hasPending(Long rentalId);

    int insertRequest(ReturnRequest request);

    Long findRentalId(Long requestId);

    LocalDateTime lockPending(@Param("requestId") Long requestId,
            @Param("rentalId") Long rentalId);

    int cancel(@Param("requestId") Long requestId, @Param("rentalId") Long rentalId,
               @Param("memberId") Long memberId, @Param("now") LocalDateTime now);

    int complete(@Param("requestId") Long requestId,
            @Param("rentalId") Long rentalId,
            @Param("adminId") Long adminId,
            @Param("now") LocalDateTime now);

    // 대여 중 분실 처리로 대기 신청을 반려 (대기 신청이 없으면 0)
    int rejectPending(@Param("rentalId") Long rentalId,
            @Param("adminId") Long adminId,
            @Param("publicReason") String publicReason,
            @Param("now") LocalDateTime now);

    int closeRental(@Param("rentalId") Long rentalId,
            @Param("effectiveAt") LocalDateTime effectiveAt,
            @Param("now") LocalDateTime now);

    int insertHistory(@Param("rental") Rental rental,
            @Param("input") CompleteReturnRequest input,
            @Param("adminId") Long adminId,
            @Param("now") LocalDateTime now);

    int insertNote(@Param("requestId") Long requestId,
            @Param("adminId") Long adminId,
            @Param("body") String body,
            @Param("now") LocalDateTime now);

    List<ReturnHistoryResponse> findHistory(Long rentalId);

    List<Note> findNotes(Long rentalId);
}
