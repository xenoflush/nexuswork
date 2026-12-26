package com.nexuswork.tracker.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 이슈-라벨 다대다 조인 테이블의 복합 기본 키 모델.
 */
@Getter
@Embeddable
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode
public class IssueLabelId implements Serializable {

    @Column(name = "issue_id", nullable = false)
    private Long issueId;

    @Column(name = "label_id", nullable = false)
    private Long labelId;
}
