package com.nexuswork.common.error;

import java.util.Map;
import lombok.Getter;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 비즈니스 규칙 위반, 권한 거부, 버전 충돌 등 예측 가능한 도메인 예외를 표현하는 런타임 예외.
 */
@Getter
public class BusinessException extends RuntimeException {

    private final ErrorCode errorCode;
    private final Map<String, Object> details;

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 기본 오류 메시지를 사용하는 비즈니스 예외를 생성한다.
     */
    public BusinessException(ErrorCode errorCode) {
        super(errorCode.getDefaultMessage());
        this.errorCode = errorCode;
        this.details = null;
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 상세 사유 메시지를 포함하는 비즈니스 예외를 생성한다.
     */
    public BusinessException(ErrorCode errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
        this.details = null;
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 충돌 버전 정보 등 추가 메타데이터를 동반하는 비즈니스 예외를 생성한다.
     */
    public BusinessException(ErrorCode errorCode, String message, Map<String, Object> details) {
        super(message);
        this.errorCode = errorCode;
        this.details = details;
    }
}
