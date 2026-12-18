package com.ssafy.bilim.rental.mapper;

import com.ssafy.bilim.item.domain.ItemStatus;
import com.ssafy.bilim.rental.domain.Rental;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;

@Mapper
public interface RentalMapper {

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
