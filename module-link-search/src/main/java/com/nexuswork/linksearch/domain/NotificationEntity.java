package com.nexuswork.linksearch.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Date: 2026-12-15
 * Author: JaeHwan
 * Purpose: @멘션 및 지켜보는 사람(Watcher) 댓글 알림 이력을 영구 보관하는 엔티티.
 */
@Getter
@Entity
@Table(name = "workspace_notification")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class NotificationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "workspace_id", nullable = false)
    private Long workspaceId;

    @Column(name = "recipient_user_id", nullable = false)
    private Long recipientUserId;

    @Column(name = "actor_id", nullable = false)
    private Long actorId;

    @Column(name = "actor_name", nullable = false, length = 120)
    private String actorName;

    @Column(name = "issue_id", nullable = false)
    private Long issueId;

    @Column(name = "issue_key", nullable = false, length = 32)
    private String issueKey;

    @Column(name = "issue_title", nullable = false, length = 255)
    private String issueTitle;

    @Column(name = "comment_id")
    private Long commentId;

    @Column(name = "notification_type", nullable = false, length = 32)
    private String notificationType;

    @Column(nullable = false, length = 300)
    private String message;

    @Column(name = "is_read", nullable = false)
    private boolean read;

    @Column(name = "read_at")
    private Instant readAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Builder
    private NotificationEntity(
            Long workspaceId,
            Long recipientUserId,
            Long actorId,
            String actorName,
            Long issueId,
            String issueKey,
            String issueTitle,
            Long commentId,
            String notificationType,
            String message
    ) {
        this.workspaceId = workspaceId;
        this.recipientUserId = recipientUserId;
        this.actorId = actorId;
        this.actorName = actorName;
        this.issueId = issueId;
        this.issueKey = issueKey;
        this.issueTitle = issueTitle;
        this.commentId = commentId;
        this.notificationType = notificationType;
        this.message = message;
        this.read = false;
        this.createdAt = Instant.now();
    }

    /**
     * Date: 2026-12-15
     * Author: JaeHwan
     * Purpose: 알림을 읽음 상태로 전환하고 읽은 시각을 기록한다.
     */
    public void markAsRead() {
        if (!read) {
            read = true;
            readAt = Instant.now();
        }
    }
}
