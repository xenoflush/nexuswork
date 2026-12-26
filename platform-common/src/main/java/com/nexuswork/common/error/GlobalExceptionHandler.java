package com.nexuswork.common.error;

import com.nexuswork.common.api.ApiResponse;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 애플리케이션 전역에서 발생하는 예외를 가로채 표준 ApiResponse 오류 형식으로 변환한다.
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 도메인 비즈니스 예외를 HTTP 상태 코드 및 표준 오류 응답으로 매핑한다.
     */
    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ApiResponse<Void>> handleBusinessException(BusinessException ex) {
        ErrorCode code = ex.getErrorCode();
        log.warn("Business exception occurred: code={}, message={}", code.getCode(), ex.getMessage());
        return ResponseEntity
                .status(code.getStatus())
                .body(ApiResponse.fail(code.getCode(), ex.getMessage(), ex.getDetails()));
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: Bean Validation(@Valid) 입력 검증 실패 필드들을 구조화하여 반환한다.
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Void>> handleValidationException(MethodArgumentNotValidException ex) {
        Map<String, Object> fieldErrors = new LinkedHashMap<>();
        for (FieldError error : ex.getBindingResult().getFieldErrors()) {
            fieldErrors.put(error.getField(), error.getDefaultMessage());
        }
        log.warn("Validation failed: fields={}", fieldErrors.keySet());
        return ResponseEntity
                .status(ErrorCode.INVALID_INPUT.getStatus())
                .body(ApiResponse.fail(
                        ErrorCode.INVALID_INPUT.getCode(),
                        ErrorCode.INVALID_INPUT.getDefaultMessage(),
                        fieldErrors
                ));
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: JPA 낙관적 락 충돌 예외를 409 버전 충돌 응답으로 변환한다.
     */
    @ExceptionHandler(OptimisticLockingFailureException.class)
    public ResponseEntity<ApiResponse<Void>> handleOptimisticLock(OptimisticLockingFailureException ex) {
        log.warn("Optimistic lock conflict: {}", ex.getMessage());
        ErrorCode code = ErrorCode.VERSION_CONFLICT;
        return ResponseEntity
                .status(code.getStatus())
                .body(ApiResponse.fail(code.getCode(), code.getDefaultMessage(), null));
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: Spring Security 인가 실패를 403 표준 응답으로 변환한다.
     */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiResponse<Void>> handleAccessDenied(AccessDeniedException ex) {
        log.warn("Access denied: {}", ex.getMessage());
        ErrorCode code = ErrorCode.FORBIDDEN;
        return ResponseEntity
                .status(code.getStatus())
                .body(ApiResponse.fail(code.getCode(), code.getDefaultMessage(), null));
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 허용 업로드 용량 초과 예외를 400 표준 파일 오류로 변환한다.
     */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ApiResponse<Void>> handleMaxUploadSize(MaxUploadSizeExceededException ex) {
        log.warn("Upload size limit exceeded: {}", ex.getMessage());
        ErrorCode code = ErrorCode.INVALID_FILE;
        return ResponseEntity
                .status(code.getStatus())
                .body(ApiResponse.fail(code.getCode(), "업로드 가능한 최대 파일 크기를 초과했습니다.", null));
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 처리되지 않은 서버 예외의 상세 스택이 외부에 노출되지 않도록 마스킹하여 반환한다.
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handleUnexpectedException(Exception ex) {
        log.error("Unhandled exception occurred", ex);
        ErrorCode code = ErrorCode.INTERNAL_ERROR;
        return ResponseEntity
                .status(code.getStatus())
                .body(ApiResponse.fail(code.getCode(), code.getDefaultMessage(), null));
    }
}
