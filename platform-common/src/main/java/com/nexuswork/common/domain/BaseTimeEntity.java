package com.nexuswork.common.domain;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import java.time.Instant;
import lombok.Getter;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 모든 JPA 엔티티의 생성 시각 및 수정 시각을 일관되게 관리하기 위한 공통 상위 매핑 클래스.
 */
@Getter
@MappedSuperclass
public abstract class BaseTimeEntity {

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 엔티티 최초 저장 전 생성·수정 타임스탬프를 초기화한다.
     */
    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 엔티티 갱신 전 수정 타임스탬프를 현재 시각으로 갱신한다.
     */
    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
    }
}
