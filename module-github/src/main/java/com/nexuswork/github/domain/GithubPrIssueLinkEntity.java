package com.nexuswork.github.domain;

import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 단일 Pull Request가 여러 작업 이슈를 참조할 수 있도록 N:M 연결을 표현하는 엔티티.
 */
@Getter
@Entity
@Table(name = "github_pr_issue_link")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class GithubPrIssueLinkEntity {

    @EmbeddedId
    private GithubPrIssueLinkId id;

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: PR과 작업 이슈 연결 레코드를 생성한다.
     */
    public GithubPrIssueLinkEntity(Long prId, Long issueId) {
        this.id = new GithubPrIssueLinkId(prId, issueId);
    }
}
