package com.nexuswork.github.domain;

import com.nexuswork.common.domain.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: GitHub 아웃바운드 API 호출을 DB 트랜잭션과 분리해 비동기 처리 및 제한 횟수 재시도를 지원하는 아웃박스 엔티티.
 */
@Getter
@Entity
@Table(name = "github_sync_outbox")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class GithubSyncOutboxEntity extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "workspace_id", nullable = false)
    private Long workspaceId;

    @Column(name = "repo_binding_id", nullable = false)
    private Long repoBindingId;

    @Column(name = "issue_id")
    private Long issueId;

    @Column(name = "event_type", nullable = false, length = 50)
    private String eventType;

    @Column(name = "payload_json", nullable = false, columnDefinition = "TEXT")
    private String payloadJson;

    @Column(nullable = false, length = 24)
    private String status;

    @Column(name = "retry_count", nullable = false)
    private int retryCount;

    @Column(name = "last_error", length = 500)
    private String lastError;

    @Builder
    private GithubSyncOutboxEntity(
            Long workspaceId,
            Long repoBindingId,
            Long issueId,
            String eventType,
            String payloadJson
    ) {
        this.workspaceId = workspaceId;
        this.repoBindingId = repoBindingId;
        this.issueId = issueId;
        this.eventType = eventType;
        this.payloadJson = payloadJson;
        this.status = "PENDING";
        this.retryCount = 0;
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 아웃바운드 API 전송 성공 시 완료 상태로 마킹한다.
     */
    public void markSent() {
        status = "SENT";
        lastError = null;
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 실패 횟수를 증가시키고 최대 재시도 도달 시 FAILED로 전환한다.
     */
    public void markFailed(String errorMessage, int maxRetries) {
        retryCount = retryCount + 1;
        lastError = errorMessage != null && errorMessage.length() > 480
                ? errorMessage.substring(0, 480)
                : errorMessage;
        status = (retryCount >= maxRetries) ? "FAILED" : "PENDING";
    }
}
