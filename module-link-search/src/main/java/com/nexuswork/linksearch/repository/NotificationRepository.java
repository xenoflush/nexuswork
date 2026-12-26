package com.nexuswork.linksearch.repository;

import com.nexuswork.linksearch.domain.NotificationEntity;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Date: 2026-12-15
 * Author: JaeHwan
 * Purpose: 워크스페이스 사용자별 @멘션·워처 알림 조회 및 읽음 처리를 담당하는 JPA 리포지토리.
 */
public interface NotificationRepository extends JpaRepository<NotificationEntity, Long> {

    List<NotificationEntity> findTop40ByWorkspaceIdAndRecipientUserIdOrderByIdDesc(
            Long workspaceId,
            Long recipientUserId
    );

    long countByWorkspaceIdAndRecipientUserIdAndReadFalse(Long workspaceId, Long recipientUserId);

    Optional<NotificationEntity> findByIdAndWorkspaceIdAndRecipientUserId(
            Long id,
            Long workspaceId,
            Long recipientUserId
    );

    @Modifying
    @Query("UPDATE NotificationEntity n SET n.read = true, n.readAt = :now "
            + "WHERE n.workspaceId = :workspaceId AND n.recipientUserId = :recipientUserId AND n.read = false")
    int markAllRead(
            @Param("workspaceId") Long workspaceId,
            @Param("recipientUserId") Long recipientUserId,
            @Param("now") Instant now
    );
}
