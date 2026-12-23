package com.ssafy.bilim.rental.mapper;

import com.ssafy.bilim.admin.dto.RentalProgress;
import com.ssafy.bilim.global.dto.PageQuery;
import com.ssafy.bilim.item.domain.ItemStatus;
import com.ssafy.bilim.rental.domain.Rental;
import com.ssafy.bilim.rental.dto.MyRentalResponse;
import com.ssafy.bilim.rental.dto.RentalSummaryResponse;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface RentalMapper {

    default List<MyRentalResponse> findMyRentals(Long memberId, RentalProgress progress, PageQuery page,
                                               LocalDateTime now) {
        return findLocalizedRentals(memberId, progress, page, now, null);
    }

    List<MyRentalResponse> findLocalizedRentals(@Param("memberId") Long memberId,
                                         @Param("progress") RentalProgress progress,
                                         @Param("page") PageQuery page, @Param("now") LocalDateTime now,
                                         @Param("locale") String locale);

    long countMyRentals(@Param("memberId") Long memberId, @Param("progress") RentalProgress progress);

    RentalSummaryResponse summarize(@Param("memberId") Long memberId, @Param("now") LocalDateTime now);

    // 연체 기록이 있는지
    int existsOverdueRental(@Param("memberId") Long memberId, @Param("now") LocalDateTime now);

    // 대여 기록 중 반납되지 않은 기록이 있는가
    int existsActiveRentalByItemId(@Param("itemId") Long itemId);

    // 대여 기록 작성
    int insertRental(Rental rental);

    // 대여에 따른 물품 상태 변경 이력 저장
    int insertRentalStatusHistory(@Param("rental") Rental rental,
                                  @Param("fromStatus") ItemStatus fromStatus,
                                  @Param("toStatus") ItemStatus toStatus,
                                  @Param("reason") String reason);
}
