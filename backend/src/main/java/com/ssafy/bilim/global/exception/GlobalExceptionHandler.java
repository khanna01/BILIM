package com.ssafy.bilim.global.exception;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;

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

    // 타입 변환 실패 : query param 및 path variable (예: ?status=INVALID_STATUS, /items/invald_path_variable)
    // /api/v1/items 및 /api/v1/admin/items 에서 물품 목록 조회 시, 잘못된 status값을 쿼리 파라미터로 넘겼을 때 500이 아닌 400 반환
    // 글자를 enum으로 바꾸다 실패하면 Spring이 MethodArgumentTypeMismatchException 을 던짐 -> 처리 핸들러가 없으면 500으로 응답
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> handleTypeMismatch() {
        return ResponseEntity.badRequest().body(ErrorResponse.from(ErrorCode.INVALID_INPUT));
    }

    // 업로드 크기 초과: application.properties의 multipart 제한을 넘으면 컨트롤러에 오기 전에 발생
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ErrorResponse> handleUploadTooLarge() {
        ErrorCode error = ErrorCode.ITEM_IMAGE_TOO_LARGE;
        return ResponseEntity.status(error.getStatus()).body(ErrorResponse.from(error));
    }

    // 형식이 깨진 multipart 요청, 또는 파일이 빠졌거나 파트 이름이 다른 요청
    @ExceptionHandler({MultipartException.class, MissingServletRequestPartException.class})
    public ResponseEntity<ErrorResponse> handleInvalidMultipart() {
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
