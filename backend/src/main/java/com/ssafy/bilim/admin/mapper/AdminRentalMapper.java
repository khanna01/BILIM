package com.ssafy.bilim.admin.mapper;

import com.ssafy.bilim.admin.dto.AdminRentalResponse;
import com.ssafy.bilim.admin.dto.AdminRentalSearch;
import com.ssafy.bilim.global.dto.PageQuery;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface AdminRentalMapper {
    List<AdminRentalResponse> findRentals(@Param("search") AdminRentalSearch search,
                                          @Param("now") LocalDateTime now,
                                          @Param("page") PageQuery page);

    long countRentals(@Param("search") AdminRentalSearch search);
}
