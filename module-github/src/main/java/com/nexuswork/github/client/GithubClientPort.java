package com.nexuswork.github.client;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: GitHub REST API 호출을 추상화하여 테스트 격리 및 타임아웃·재시도 제어를 가능하게 하는 포트 인터페이스.
 */
public interface GithubClientPort {

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 저장소 접근 가능 여부와 기본 브랜치 정보를 원격 GitHub API로 검증한다.
     */
    String verifyRepositoryAndGetDefaultBranch(String accessToken, String repoFullName);

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 기준 브랜치의 최신 커밋 SHA를 기반으로 GitHub 원격 저장소에 새 작업 브랜치를 생성한다.
     */
    String createBranch(String accessToken, String repoFullName, String baseBranch, String newBranchName);

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: Pull Request에 코멘트를 등록하고 생성된 GitHub 코멘트 ID를 반환한다.
     */
    Long postPullRequestComment(String accessToken, String repoFullName, int prNumber, String body);
}
