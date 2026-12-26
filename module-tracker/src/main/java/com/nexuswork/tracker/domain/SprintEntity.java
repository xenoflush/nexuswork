package com.nexuswork.tracker.domain;

import com.nexuswork.common.domain.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 프로젝트 내 스크럼 반복 주기(스프린트)와 기간·상태를 관리하는 엔티티.
 */
@Getter
@Entity
@Table(name = "tracker_sprint")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SprintEntity extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(length = 500)
    private String goal;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SprintState state;

    @Column(name = "start_date")
    private LocalDate startDate;

    @Column(name = "end_date")
    private LocalDate endDate;

    @Builder
    private SprintEntity(
            Long projectId,
            String name,
            String goal,
            SprintState state,
            LocalDate startDate,
            LocalDate endDate
    ) {
        this.projectId = projectId;
        this.name = name;
        this.goal = goal;
        this.state = state != null ? state : SprintState.PLANNED;
        this.startDate = startDate;
        this.endDate = endDate;
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 스프린트를 ACTIVE 상태로 시작하고 시작일·종료일을 기록한다.
     */
    public void start(LocalDate start, LocalDate end) {
        state = SprintState.ACTIVE;
        startDate = start;
        endDate = end;
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 진행 중인 스프린트를 종료 상태(CLOSED)로 전환한다.
     */
    public void close() {
        state = SprintState.CLOSED;
    }
}
