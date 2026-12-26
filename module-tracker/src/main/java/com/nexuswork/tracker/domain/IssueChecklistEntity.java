package com.nexuswork.tracker.domain;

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
 * Purpose: 이슈 내부의 경량 실행 항목(체크리스트)과 완료 상태를 관리하는 엔티티.
 */
@Getter
@Entity
@Table(name = "tracker_issue_checklist")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class IssueChecklistEntity extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "issue_id", nullable = false)
    private Long issueId;

    @Column(nullable = false, length = 255)
    private String title;

    @Column(nullable = false)
    private boolean completed;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(name = "created_by", nullable = false)
    private Long createdBy;

    @Builder
    private IssueChecklistEntity(Long issueId, String title, boolean completed, int sortOrder, Long createdBy) {
        this.issueId = issueId;
        this.title = title;
        this.completed = completed;
        this.sortOrder = sortOrder;
        this.createdBy = createdBy;
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 체크리스트 항목의 완료 상태를 반전하거나 지정 상태로 갱신한다.
     */
    public void toggleCompleted() {
        completed = !completed;
    }
}
