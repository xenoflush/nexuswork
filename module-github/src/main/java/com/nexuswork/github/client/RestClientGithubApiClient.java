package com.nexuswork.github.client;

import com.nexuswork.common.error.BusinessException;
import com.nexuswork.common.error.ErrorCode;
import com.fasterxml.jackson.databind.JsonNode;
import java.time.Duration;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: Spring RestClient와 명시적 연결·읽기 타임아웃(3s/5s)으로 GitHub REST API v3을 안전하게 호출한다.
 */
@Slf4j
@Component
public class RestClientGithubApiClient implements GithubClientPort {

    private static final String GITHUB_API_BASE = "https://api.github.com";
    private static final String ACCEPT_HEADER = "application/vnd.github+json";

    private final RestClient restClient;

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 타임아웃과 GitHub API 기본 헤더가 적용된 RestClient를 초기화한다.
     */
    public RestClientGithubApiClient() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout((int) Duration.ofSeconds(3).toMillis());
        factory.setReadTimeout((int) Duration.ofSeconds(5).toMillis());

        this.restClient = RestClient.builder()
                .baseUrl(GITHUB_API_BASE)
                .requestFactory(factory)
                .defaultHeader(HttpHeaders.ACCEPT, ACCEPT_HEADER)
                .defaultHeader("X-GitHub-Api-Version", "2022-11-28")
                .build();
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: GitHub 저장소 메타데이터를 조회해 토큰 유효성을 검증하고 기본 브랜치를 반환한다.
     */
    @Override
    public String verifyRepositoryAndGetDefaultBranch(String accessToken, String repoFullName) {
        try {
            JsonNode repo = restClient.get()
                    .uri("/repos/{repo}", repoFullName)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                    .retrieve()
                    .body(JsonNode.class);
            if (repo == null) {
                throw new BusinessException(ErrorCode.GITHUB_API_ERROR, "GitHub 저장소 응답이 비어 있습니다.");
            }
            return repo.path("default_branch").asText("main");
        } catch (RestClientException ex) {
            log.warn("GitHub repository verify failed: repo={}, reason={}", repoFullName, ex.getMessage());
            throw new BusinessException(ErrorCode.GITHUB_API_ERROR, "GitHub 저장소 조회에 실패했습니다: " + repoFullName);
        }
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 기준 브랜치 HEAD SHA를 조회해 원격 GitHub 저장소에 새 브랜치를 생성하고 브라우저 URL을 반환한다.
     */
    @Override
    public String createBranch(String accessToken, String repoFullName, String baseBranch, String newBranchName) {
        try {
            JsonNode refNode = restClient.get()
                    .uri("/repos/{repo}/git/ref/heads/{branch}", repoFullName, baseBranch)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                    .retrieve()
                    .body(JsonNode.class);

            String baseSha = refNode != null ? refNode.path("object").path("sha").asText("") : "";
            if (baseSha.isBlank()) {
                throw new BusinessException(ErrorCode.GITHUB_API_ERROR, "기준 브랜치 SHA를 찾을 수 없습니다: " + baseBranch);
            }

            restClient.post()
                    .uri("/repos/{repo}/git/refs", repoFullName)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("ref", "refs/heads/" + newBranchName, "sha", baseSha))
                    .retrieve()
                    .toBodilessEntity();

            return "https://github.com/" + repoFullName + "/tree/" + newBranchName;
        } catch (RestClientException ex) {
            log.warn("GitHub branch creation failed: repo={}, branch={}, reason={}",
                    repoFullName, newBranchName, ex.getMessage());
            throw new BusinessException(ErrorCode.GITHUB_API_ERROR, "GitHub 브랜치 생성에 실패했습니다.");
        }
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: Pull Request에 코멘트를 게시하고 생성된 GitHub 코멘트 ID를 반환한다.
     */
    @Override
    public Long postPullRequestComment(String accessToken, String repoFullName, int prNumber, String body) {
        try {
            JsonNode response = restClient.post()
                    .uri("/repos/{repo}/issues/{prNumber}/comments", repoFullName, prNumber)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("body", body))
                    .retrieve()
                    .body(JsonNode.class);
            return (response != null && response.hasNonNull("id")) ? response.get("id").asLong() : null;
        } catch (RestClientException ex) {
            log.warn("GitHub PR comment failed: repo={}, prNumber={}, reason={}",
                    repoFullName, prNumber, ex.getMessage());
            throw new BusinessException(ErrorCode.GITHUB_API_ERROR, "GitHub PR 코멘트 등록에 실패했습니다.");
        }
    }
}
