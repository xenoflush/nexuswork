package com.nexuswork.github.domain;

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
 * Purpose: PR-이슈 다대다 매핑 테이블의 복합 기본 키 모델.
 */
@Getter
@Embeddable
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode
public class GithubPrIssueLinkId implements Serializable {

    @Column(name = "pr_id", nullable = false)
    private Long prId;

    @Column(name = "issue_id", nullable = false)
    private Long issueId;
}
