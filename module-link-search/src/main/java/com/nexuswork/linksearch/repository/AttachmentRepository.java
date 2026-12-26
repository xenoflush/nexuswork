package com.nexuswork.linksearch.repository;

import com.nexuswork.linksearch.domain.AttachmentEntity;
import com.nexuswork.linksearch.domain.EntityType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 첨부파일 메타데이터 조회 및 저장을 담당하는 JPA 리포지토리.
 */
public interface AttachmentRepository extends JpaRepository<AttachmentEntity, Long> {

    Optional<AttachmentEntity> findByIdAndWorkspaceId(Long id, Long workspaceId);

    long countByWorkspaceIdAndEntityTypeAndEntityId(Long workspaceId, EntityType entityType, Long entityId);

    @Query("SELECT COALESCE(SUM(a.fileSize), 0) FROM AttachmentEntity a WHERE a.workspaceId = :workspaceId")
    long sumFileSizeByWorkspaceId(@Param("workspaceId") Long workspaceId);
}
