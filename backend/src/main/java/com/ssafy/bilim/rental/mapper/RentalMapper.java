package com.ssafy.bilim.rental.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;

@Mapper
public interface RentalMapper {

    // 연체 기록이 있는지
    int existsOverdueRental(@Param("memberId") Long memberId, @Param("now") LocalDateTime now);

    // 대여 기록 중 반납되지 않은 기록이 있는가
    int existsActiveRentalByItemId(@Param("itemId") Long itemId);
}
