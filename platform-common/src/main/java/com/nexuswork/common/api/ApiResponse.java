package com.nexuswork.common.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import java.util.Map;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 모든 REST API 엔드포인트에서 일관된 응답 구조와 에러 페이로드를 제공하기 위한 공통 응답 래퍼.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiResponse<T>(
        boolean success,
        T data,
        ErrorDetail error,
        Instant timestamp
) {

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 성공 응답 객체를 생성한다.
     */
    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(true, data, null, Instant.now());
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 데이터 본문이 없는 성공 응답 객체를 생성한다.
     */
    public static ApiResponse<Void> ok() {
        return new ApiResponse<>(true, null, null, Instant.now());
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 오류 코드와 상세 메타데이터를 포함한 실패 응답 객체를 생성한다.
     */
    public static ApiResponse<Void> fail(String code, String message, Map<String, Object> details) {
        return new ApiResponse<>(false, null, new ErrorDetail(code, message, details), Instant.now());
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: API 실패 시 오류 코드, 사용자 메시지, 충돌/검증 상세 정보를 담는 내부 레코드.
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record ErrorDetail(
            String code,
            String message,
            Map<String, Object> details
    ) {
    }
}
