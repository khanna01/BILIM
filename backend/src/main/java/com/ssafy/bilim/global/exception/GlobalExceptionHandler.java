package com.ssafy.bilim.global.exception;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ErrorResponse> handleBusinessException(BusinessException e) {
        ErrorCode error = e.getErrorCode();
        return ResponseEntity.status(error.getStatus()).body(ErrorResponse.from(error));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidationException(MethodArgumentNotValidException e) {
        // 거절된 입력값은 반환하지 않고 검증 메시지만 사용
        String message = e.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getDefaultMessage())
                .filter(text -> text != null && !text.isBlank())
                .findFirst()
                .orElse(ErrorCode.INVALID_INPUT.getMessage());
        return ResponseEntity.badRequest()
                .body(new ErrorResponse(ErrorCode.INVALID_INPUT.name(), message));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleInvalidBody() {
        return ResponseEntity.badRequest().body(ErrorResponse.from(ErrorCode.INVALID_INPUT));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleUnexpectedException(Exception e) {
        if (e instanceof org.springframework.web.ErrorResponse error) {
            var status = error.getStatusCode();
            if (status.is5xxServerError()) {
                log.error("요청 처리 실패", e);
            }
            HttpStatus httpStatus = HttpStatus.resolve(status.value());
            String code = httpStatus != null ? httpStatus.name() : "HTTP_" + status.value();
            String message = switch (status.value()) {
                case 405 -> "지원하지 않는 HTTP 메서드입니다.";
                case 415 -> "지원하지 않는 콘텐츠 유형입니다.";
                default -> status.is5xxServerError()
                        ? ErrorCode.INTERNAL_SERVER_ERROR.getMessage()
                        : ErrorCode.INVALID_INPUT.getMessage();
            };
            return ResponseEntity.status(status).headers(error.getHeaders())
                    .body(new ErrorResponse(code, message));
        }
        log.error("요청 처리 실패", e);
        return ResponseEntity.internalServerError()
                .body(ErrorResponse.from(ErrorCode.INTERNAL_SERVER_ERROR));
    }
}
