package com.ssafy.bilim.admin.mapper;

import com.ssafy.bilim.admin.dto.AdminReturnRequestResponse;
import com.ssafy.bilim.global.dto.PageQuery;
import com.ssafy.bilim.rental.domain.ReturnRequestStatus;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface AdminReturnRequestMapper {
    List<AdminReturnRequestResponse> findRequests(@Param("status") ReturnRequestStatus status,
                                                  @Param("page") PageQuery page);

    long countRequests(@Param("status") ReturnRequestStatus status);
}
