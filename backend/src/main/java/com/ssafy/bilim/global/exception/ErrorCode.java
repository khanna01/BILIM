package com.ssafy.bilim.global.exception;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum ErrorCode {
    // 공통
    INVALID_INPUT(HttpStatus.BAD_REQUEST, "입력값을 확인해 주세요."),
    INTERNAL_SERVER_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "요청 처리 중 오류가 발생했습니다."),

    // 회원
    DUPLICATE_EMAIL(HttpStatus.CONFLICT, "이미 가입된 이메일입니다."),

    // 물품
    INVALID_ITEM_STATUS(HttpStatus.BAD_REQUEST, "등록할 수 없는 물품 상태입니다."),
    DUPLICATE_MANAGEMENT_CODE(HttpStatus.CONFLICT, "이미 등록된 관리번호입니다."),
    ITEM_NOT_FOUND(HttpStatus.NOT_FOUND, "물품을 찾을 수 없습니다."),

    //

    ;

    private final HttpStatus status;
    private final String message;
}
