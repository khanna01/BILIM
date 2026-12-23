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
    MEMBER_NOT_FOUND(HttpStatus.NOT_FOUND, "회원을 찾을 수 없습니다."),
    DUPLICATE_EMAIL(HttpStatus.CONFLICT, "이미 가입된 이메일입니다."),
    INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, "이메일 또는 비밀번호가 일치하지 않습니다."),
    PASSWORD_MISMATCH(HttpStatus.BAD_REQUEST, "현재 비밀번호가 일치하지 않습니다."),
    UNRETURNED_RENTAL_EXISTS(HttpStatus.CONFLICT, "반납이 끝나지 않은 대여가 있어 탈퇴할 수 없습니다."),
    MEMBER_STATUS_NOT_CHANGEABLE(HttpStatus.CONFLICT, "이용 상태를 바꿀 수 없는 회원입니다."),
    INVALID_ACCESS_TOKEN(HttpStatus.UNAUTHORIZED, "유효하지 않은 액세스 토큰입니다."),
    EXPIRED_ACCESS_TOKEN(HttpStatus.UNAUTHORIZED, "만료된 액세스 토큰입니다."),
    INVALID_REFRESH_TOKEN(HttpStatus.UNAUTHORIZED, "유효하지 않은 리프레시 토큰입니다."),
    INVALID_SESSION(HttpStatus.UNAUTHORIZED, "유효하지 않은 로그인 세션입니다."),
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "인증이 필요합니다."),
    FORBIDDEN(HttpStatus.FORBIDDEN, "접근 권한이 없습니다."),
    INVALID_RESET_TOKEN(HttpStatus.BAD_REQUEST, "링크가 만료됐거나 이미 사용됐습니다. 재설정 메일을 다시 요청해 주세요."),
    PASSWORD_RESET_CLOSED(HttpStatus.TOO_MANY_REQUESTS, "지금은 재설정 메일을 보낼 수 없습니다. 나중에 다시 시도해 주세요."),
    MAIL_NOT_CONFIGURED(HttpStatus.SERVICE_UNAVAILABLE, "비밀번호 찾기를 준비하고 있습니다. 관리자에게 문의해 주세요."),

    // 구글 로그인
    INVALID_GOOGLE_TOKEN(HttpStatus.UNAUTHORIZED, "구글 계정을 확인하지 못했습니다. 다시 시도해 주세요."),
    EMAIL_ALREADY_REGISTERED(HttpStatus.CONFLICT, "같은 이메일로 가입한 계정이 있습니다. 이메일과 비밀번호로 로그인해 주세요."),
    WITHDRAWN_ACCOUNT(HttpStatus.CONFLICT, "탈퇴한 계정입니다. 같은 이메일로 다시 가입할 수 없습니다."),
    GOOGLE_ACCOUNT_MISMATCH(HttpStatus.BAD_REQUEST, "가입할 때 쓴 구글 계정을 골라 주세요."),
    GOOGLE_UNAVAILABLE(HttpStatus.BAD_GATEWAY, "구글에 연결하지 못했습니다. 잠시 후 다시 시도해 주세요."),
    GOOGLE_NOT_CONFIGURED(HttpStatus.SERVICE_UNAVAILABLE, "구글 로그인을 아직 쓸 수 없습니다."),

    // 물품
    TRANSLATION_CONFLICT(HttpStatus.CONFLICT, "원문 또는 번역이 변경되었습니다. 다시 확인해 주세요."),
    INVALID_ITEM_STATUS(HttpStatus.BAD_REQUEST, "등록할 수 없는 물품 상태입니다."),
    DUPLICATE_MANAGEMENT_CODE(HttpStatus.CONFLICT, "이미 등록된 관리번호입니다."),
    ITEM_NOT_FOUND(HttpStatus.NOT_FOUND, "물품을 찾을 수 없습니다."),
    ITEM_NOT_DISPOSABLE(HttpStatus.CONFLICT, "폐기할 수 없는 물품 상태입니다."),
    ITEM_IN_USE(HttpStatus.CONFLICT, "진행 중인 대여나 대기 요청이 있어 폐기할 수 없습니다."),
    ITEM_STATUS_NOT_CHANGEABLE(HttpStatus.CONFLICT, "현재 상태에서 변경할 수 없는 물품 상태입니다."),
    INVALID_ITEM_IMAGE(HttpStatus.BAD_REQUEST, "5,000만 화소 이하의 JPG 또는 PNG 사진만 올릴 수 있습니다."),
    ITEM_IMAGE_TOO_LARGE(HttpStatus.CONTENT_TOO_LARGE, "사진은 한 장에 20MB, 한 번에 모두 합쳐 90MB까지 올릴 수 있습니다."),
    ITEM_IMAGE_NOT_STORABLE(HttpStatus.CONTENT_TOO_LARGE, "저장하기에 너무 큰 사진입니다. JPG로 바꾸거나 가로·세로를 2,000화소 이하로 줄여 올려 주세요."),
    ITEM_IMAGE_BUSY(HttpStatus.SERVICE_UNAVAILABLE, "지금 사진을 올리는 사람이 많습니다. 잠시 후 다시 올려 주세요."),
    ITEM_IMAGE_LIMIT_EXCEEDED(HttpStatus.CONFLICT, "사진은 물품마다 5장까지 등록할 수 있습니다."),
    ITEM_IMAGE_NOT_FOUND(HttpStatus.NOT_FOUND, "사진을 찾을 수 없습니다."),

    // AI
    AI_NOT_CONFIGURED(HttpStatus.SERVICE_UNAVAILABLE, "AI 기능이 아직 설정되지 않았습니다. 직접 입력해 주세요."),
    AI_REQUEST_FAILED(HttpStatus.BAD_GATEWAY, "AI가 답하지 못했습니다. 다시 시도하거나 직접 입력해 주세요."),

    // 챗봇
    CHAT_LIMIT_EXCEEDED(HttpStatus.TOO_MANY_REQUESTS, "오늘 질문할 수 있는 횟수를 모두 썼습니다. 내일 다시 이용해 주세요."),
    CHAT_CLOSED(HttpStatus.TOO_MANY_REQUESTS, "오늘 챗봇 이용량이 모두 찼습니다. 내일 다시 이용해 주세요."),
    CHAT_BUSY(HttpStatus.TOO_MANY_REQUESTS, "지금 다른 질문에 답하고 있습니다. 잠시 후 다시 시도해 주세요."),

    // 대여
    RENTAL_NOT_FOUND(HttpStatus.NOT_FOUND, "대여를 찾을 수 없습니다."),
    RETURN_NOT_FOUND(HttpStatus.NOT_FOUND, "반납 신청을 찾을 수 없습니다."),
    RETURN_CONFLICT(HttpStatus.CONFLICT, "현재 상태에서는 반납을 처리할 수 없습니다."),
    RETURN_PENDING(HttpStatus.CONFLICT, "이미 반납 신청이 대기 중입니다."),
    MEMBER_NOT_RENTABLE(HttpStatus.FORBIDDEN,"대여가 불가능한 회원입니다."),
    OVERDUE_RENTAL_EXISTS(HttpStatus.CONFLICT,"연체 중인 물품이 있어 대여할 수 없습니다."),
    ITEM_NOT_AVAILABLE(HttpStatus.CONFLICT,"대여 가능한 상태의 물품이 아닙니다."),
    ACTIVE_RENTAL_EXISTS(HttpStatus.CONFLICT,"이미 대여 중인 물품입니다."),

    // 시각 오픈 대기열
    OPEN_TIME_LOCKED(HttpStatus.CONFLICT, "대기열 접수가 시작된 물품은 오픈 시각을 바꿀 수 없습니다."),
    ITEM_NOT_OPEN_YET(HttpStatus.CONFLICT, "아직 오픈 전인 물품입니다."),
    QUEUE_REQUIRED(HttpStatus.CONFLICT, "시각 오픈 물품은 대기열로 신청해 주세요."),
    QUEUE_NOT_USED(HttpStatus.CONFLICT, "시각 오픈 물품이 아닙니다. 바로 대여해 주세요."),
    QUEUED_RENTAL_EXISTS(HttpStatus.CONFLICT, "시각 오픈 물품은 한 사람이 하나만 빌릴 수 있습니다."),
    QUEUE_ENTRY_NOT_FOUND(HttpStatus.NOT_FOUND, "대기열 접수를 찾을 수 없습니다."),

    ;

    private final HttpStatus status;
    private final String message;
}