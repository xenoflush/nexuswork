package com.nexuswork.github.client;

import com.nexuswork.common.error.BusinessException;
import com.nexuswork.common.error.ErrorCode;
import com.fasterxml.jackson.databind.JsonNode;
import java.time.Duration;
import java.util.Map;
import java.util.regex.Pattern;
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
 * Purpose: Spring RestClient와 명시적 연결·읽기 타임아웃(3s/5s) 및 저장소/브랜치 경로 검증으로 GitHub REST API v3을 안전하게 호출한다.
 */
@Slf4j
@Component
public class RestClientGithubApiClient implements GithubClientPort {

    private static final String GITHUB_API_BASE = "https://api.github.com";
    private static final String ACCEPT_HEADER = "application/vnd.github+json";
    private static final Pattern REPO_FULL_NAME_PATTERN = Pattern.compile("^[A-Za-z0-9._-]+/[A-Za-z0-9._-]+$");
    private static final Pattern BRANCH_NAME_PATTERN = Pattern.compile("^[A-Za-z0-9._/-]+$");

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
        String[] parts = splitAndValidateRepo(repoFullName);
        String owner = parts[0];
        String repo = parts[1];
        try {
            JsonNode repoNode = restClient.get()
                    .uri("/repos/{owner}/{repo}", owner, repo)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                    .retrieve()
                    .body(JsonNode.class);
            if (repoNode == null) {
                throw new BusinessException(ErrorCode.GITHUB_API_ERROR, "GitHub 저장소 응답이 비어 있습니다.");
            }
            return repoNode.path("default_branch").asText("main");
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
        String[] parts = splitAndValidateRepo(repoFullName);
        String owner = parts[0];
        String repo = parts[1];
        validateBranchName(baseBranch);
        validateBranchName(newBranchName);
        String[] baseSegments = baseBranch.split("/");
        try {
            JsonNode refNode = restClient.get()
                    .uri(builder -> builder
                            .path("/repos/{owner}/{repo}/git/ref/heads")
                            .pathSegment(baseSegments)
                            .build(owner, repo))
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                    .retrieve()
                    .body(JsonNode.class);

            String baseSha = refNode != null ? refNode.path("object").path("sha").asText("") : "";
            if (baseSha.isBlank()) {
                throw new BusinessException(ErrorCode.GITHUB_API_ERROR, "기준 브랜치 SHA를 찾을 수 없습니다: " + baseBranch);
            }

            restClient.post()
                    .uri("/repos/{owner}/{repo}/git/refs", owner, repo)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("ref", "refs/heads/" + newBranchName, "sha", baseSha))
                    .retrieve()
                    .toBodilessEntity();

            return "https://github.com/" + owner + "/" + repo + "/tree/" + newBranchName;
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
        String[] parts = splitAndValidateRepo(repoFullName);
        String owner = parts[0];
        String repo = parts[1];
        if (prNumber <= 0) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "유효하지 않은 Pull Request 번호입니다.");
        }
        try {
            JsonNode response = restClient.post()
                    .uri("/repos/{owner}/{repo}/issues/{prNumber}/comments", owner, repo, prNumber)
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

    private String[] splitAndValidateRepo(String repoFullName) {
        if (repoFullName == null
                || !REPO_FULL_NAME_PATTERN.matcher(repoFullName).matches()
                || repoFullName.contains("..")) {
            log.warn("Rejected invalid GitHub repository path: repo={}", repoFullName);
            throw new BusinessException(ErrorCode.INVALID_INPUT, "유효하지 않은 GitHub 저장소 형식입니다(owner/repo).");
        }
        return repoFullName.split("/", 2);
    }

    private void validateBranchName(String branchName) {
        if (branchName == null
                || branchName.isBlank()
                || branchName.startsWith("/")
                || branchName.startsWith("-")
                || branchName.endsWith("/")
                || branchName.contains("..")
                || !BRANCH_NAME_PATTERN.matcher(branchName).matches()) {
            log.warn("Rejected invalid GitHub branch name: branch={}", branchName);
            throw new BusinessException(ErrorCode.INVALID_INPUT, "유효하지 않은 GitHub 브랜치명입니다.");
        }
    }
}
