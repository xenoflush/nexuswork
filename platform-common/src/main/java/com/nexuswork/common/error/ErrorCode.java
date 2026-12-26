package com.nexuswork.common.error;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 도메인, 보안, 입력 검증 및 동시성 충돌 상황에서 사용하는 표준 오류 코드 열거형.
 */
@Getter
@RequiredArgsConstructor
public enum ErrorCode {

    INVALID_INPUT(HttpStatus.BAD_REQUEST, "COMMON_400", "잘못된 요청 파라미터입니다."),
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "AUTH_401", "인증이 필요합니다."),
    INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, "AUTH_401_CRED", "이메일 또는 비밀번호가 올바르지 않습니다."),
    FORBIDDEN(HttpStatus.FORBIDDEN, "AUTH_403", "해당 리소스에 대한 접근 권한이 없습니다."),
    RESOURCE_NOT_FOUND(HttpStatus.NOT_FOUND, "COMMON_404", "요청한 리소스를 찾을 수 없습니다."),
    DUPLICATE_RESOURCE(HttpStatus.CONFLICT, "COMMON_409_DUP", "이미 존재하는 리소스입니다."),
    VERSION_CONFLICT(HttpStatus.CONFLICT, "WIKI_409_VER", "다른 사용자가 먼저 문서를 수정했습니다. 최신 버전과 비교해 주세요."),
    INVALID_WORKFLOW_TRANSITION(HttpStatus.BAD_REQUEST, "TRACKER_400_WF", "허용되지 않은 이슈 상태 전이입니다."),
    ACTIVE_SPRINT_EXISTS(HttpStatus.CONFLICT, "TRACKER_409_SPRINT", "이미 진행 중인 스프린트가 존재합니다."),
    INVALID_RANK_RANGE(HttpStatus.BAD_REQUEST, "TRACKER_400_RANK", "유효하지 않은 정렬 순위 범위입니다."),
    ISSUE_CYCLE_DETECTED(HttpStatus.BAD_REQUEST, "TRACKER_400_CYCLE", "이슈 간 순환 계층 또는 순환 블로킹 관계가 감지되었습니다."),
    PAGE_CYCLE_DETECTED(HttpStatus.BAD_REQUEST, "WIKI_400_CYCLE", "상위 문서를 자신의 하위 문서 아래로 이동할 수 없습니다."),
    UNSAFE_CONTENT(HttpStatus.BAD_REQUEST, "WIKI_400_XSS", "허용되지 않은 문서 구조 또는 위험한 링크가 포함되어 있습니다."),
    INVALID_FILE(HttpStatus.BAD_REQUEST, "FILE_400", "허용되지 않은 파일 형식이거나 용량을 초과했습니다."),
    GITHUB_SIGNATURE_INVALID(HttpStatus.UNAUTHORIZED, "GITHUB_401_SIG", "GitHub Webhook 서명 검증에 실패했습니다."),
    GITHUB_API_ERROR(HttpStatus.BAD_GATEWAY, "GITHUB_502_API", "GitHub API 연동 호출에 실패했습니다."),
    TOO_MANY_REQUESTS(HttpStatus.TOO_MANY_REQUESTS, "COMMON_429", "요청이 너무 많습니다. 잠시 후 다시 시도해 주세요."),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "COMMON_500", "서버 내부 오류가 발생했습니다.");

    private final HttpStatus status;
    private final String code;
    private final String defaultMessage;
}
