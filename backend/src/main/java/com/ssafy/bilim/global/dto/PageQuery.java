package com.ssafy.bilim.global.dto;

import com.ssafy.bilim.global.exception.BusinessException;
import com.ssafy.bilim.global.exception.ErrorCode;

// 목록 요청의 페이지 조건. page는 1부터 시작한다.
public record PageQuery(int page, int size) {
    private static final int MAX_SIZE = 100;

    public PageQuery {
        if (page < 1 || size < 1 || size > MAX_SIZE) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }
    }

    // SQL의 OFFSET 값. 큰 page에서 int 범위를 넘지 않도록 long으로 계산한다.
    public long offset() {
        return (page - 1L) * size;
    }
}
