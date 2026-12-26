package com.nexuswork.tracker.domain;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Date: 2026-11-24
 * Author: Antigravity
 * Purpose: 이슈 상태 변경·댓글 등 주요 이벤트 알림을 수신하는 지켜보는 사람(Watcher) 엔티티.
 */
@Getter
@Entity
@Table(name = "tracker_issue_watcher")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class IssueWatcherEntity {

    @EmbeddedId
    private IssueWatcherId id;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    /**
     * Date: 2026-11-24
     * Author: Antigravity
     * Purpose: 이슈 워처 매핑 엔티티를 생성한다.
     */
    public IssueWatcherEntity(Long issueId, Long userId) {
        this.id = new IssueWatcherId(issueId, userId);
        this.createdAt = Instant.now();
    }
}
