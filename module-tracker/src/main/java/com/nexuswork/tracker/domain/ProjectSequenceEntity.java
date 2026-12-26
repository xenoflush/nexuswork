package com.nexuswork.tracker.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 프로젝트별 이슈 번호 채번(PROJ-1, PROJ-2) 시 동시성 충돌을 방지하기 위한 시퀀스 테이블 엔티티.
 */
@Getter
@Entity
@Table(name = "tracker_project_sequence")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ProjectSequenceEntity {

    @Id
    @Column(name = "project_id")
    private Long projectId;

    @Column(name = "last_seq", nullable = false)
    private long lastSeq;

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 프로젝트 생성 시 초기 시퀀스를 0으로 생성한다.
     */
    public ProjectSequenceEntity(Long projectId) {
        this.projectId = projectId;
        this.lastSeq = 0L;
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 비관적 잠금 하에서 다음 이슈 순번을 1 증가시켜 반환한다.
     */
    public long nextSequence() {
        lastSeq = lastSeq + 1L;
        return lastSeq;
    }
}
