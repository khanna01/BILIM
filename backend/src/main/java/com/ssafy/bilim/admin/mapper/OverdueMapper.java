package com.ssafy.bilim.admin.mapper;

import com.ssafy.bilim.admin.dto.OverdueMemberResponse;
import com.ssafy.bilim.admin.dto.OverdueRentalResponse;
import com.ssafy.bilim.global.dto.PageQuery;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface OverdueMapper {
    List<OverdueRentalResponse> findOverdueRentals(@Param("now") LocalDateTime now, @Param("page") PageQuery page);

    long countOverdueRentals(@Param("now") LocalDateTime now);

    // 연체 중이면서 반납 신청이 대기 중인 대여 (늦은 신청)
    long countOverduePending(@Param("now") LocalDateTime now);

    List<OverdueMemberResponse> findOverdueMembers(@Param("now") LocalDateTime now, @Param("page") PageQuery page);

    long countOverdueMembers(@Param("now") LocalDateTime now);
}
