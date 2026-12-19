package com.ssafy.bilim.admin.service;

import com.ssafy.bilim.admin.dto.AdminReturnRequestResponse;
import com.ssafy.bilim.admin.mapper.AdminReturnRequestMapper;
import com.ssafy.bilim.global.dto.PageQuery;
import com.ssafy.bilim.global.dto.PageResponse;
import com.ssafy.bilim.rental.domain.ReturnRequestStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class AdminReturnRequestQueryService {
    private final AdminReturnRequestMapper requests;

    public PageResponse<AdminReturnRequestResponse> getRequests(ReturnRequestStatus status, PageQuery page) {
        return PageResponse.of(requests.findRequests(status, page), page, requests.countRequests(status));
    }
}
