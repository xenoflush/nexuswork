package com.nexuswork.tracker.domain;

import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 이슈에 부착된 라벨 매핑 엔티티.
 */
@Getter
@Entity
@Table(name = "tracker_issue_label")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class IssueLabelEntity {

    @EmbeddedId
    private IssueLabelId id;

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 이슈 ID와 라벨 ID 매핑을 생성한다.
     */
    public IssueLabelEntity(Long issueId, Long labelId) {
        this.id = new IssueLabelId(issueId, labelId);
    }
}
