# NexusWork — Integrated Work Tracker, Knowledge Base & GitHub Platform

> 프로젝트·이슈·WBS 간트·지식 문서 트리·GitHub 개발 연동을 단일 모듈러 모놀리스(Spring Boot 3.3 + JPA/MyBatis 하이브리드)와 SaaS 다크 인디고/슬레이트 React 콘솔로 통합한 협업 플랫폼입니다.

<p align="left">
  <img src="https://img.shields.io/badge/Java-17-007396?style=for-the-badge&logo=openjdk&logoColor=white" alt="Java 17" />
  <img src="https://img.shields.io/badge/Spring_Boot-3.3.3-6DB33F?style=for-the-badge&logo=springboot&logoColor=white" alt="Spring Boot 3.3.3" />
  <img src="https://img.shields.io/badge/Spring_Security-JWT_RBAC-6DB33F?style=for-the-badge&logo=springsecurity&logoColor=white" alt="Spring Security" />
  <img src="https://img.shields.io/badge/MyBatis-3.0.3-D93025?style=for-the-badge" alt="MyBatis 3.0.3" />
  <img src="https://img.shields.io/badge/React-18.3-61DAFB?style=for-the-badge&logo=react&logoColor=black" alt="React 18" />
  <img src="https://img.shields.io/badge/TypeScript-5.6-3178C6?style=for-the-badge&logo=typescript&logoColor=white" alt="TypeScript 5.6" />
  <img src="https://img.shields.io/badge/Tailwind_CSS-3.4-06B6D4?style=for-the-badge&logo=tailwindcss&logoColor=white" alt="Tailwind CSS" />
  <img src="https://img.shields.io/badge/PostgreSQL-16-4169E1?style=for-the-badge&logo=postgresql&logoColor=white" alt="PostgreSQL 16" />
</p>

---

## 목차

1. [프로젝트 소개](#프로젝트-소개)
2. [Stacks & 실행환경](#stacks--실행환경)
3. [아키텍쳐 & 모듈 토폴로지](#아키텍쳐--모듈-토폴로지)
4. [API 명세서](#api-명세서)
5. [ERD · 데이터베이스 모델](#erd--데이터베이스-모델)
6. [주요 기능](#주요-기능)
7. [기술적 의사결정](#기술적-의사결정)
8. [성능·동시성 최적화](#성능동시성-최적화)
9. [트러블슈팅](#트러블슈팅)
10. [실행 방법 · 테스트 가이드](#실행-방법--테스트-가이드)

---

## 프로젝트 소개

기존의 분리된 작업 트래커·위키·코드 저장소 환경에서는 기획 문서와 개발 태스크의 컨텍스트가 단절되고, 상태 전이·PR·댓글·알림을 수동으로 동기화해야 하는 비효율이 발생합니다.

NexusWork는 5개 도메인 모듈(`workspace`, `tracker`, `wiki`, `link-search`, `github`)과 공통 코어(`platform-common`), 부트스트랩(`platform-bootstrap`), React 콘솔(`frontend`)을 계층화된 모듈러 모놀리스로 구성해 다음을 달성합니다.

- 양방향 지식-작업-개발 그래프: 지식 문서 내 `workIssueEmbed` 임베드·텍스트 선택 파생 이슈 생성(`DERIVED_FROM`)·역방향 백링크·GitHub PR/커밋/브랜치를 하나의 추적 그래프로 연결합니다.
- 하이브리드 영속성(JPA + MyBatis): 상태 변경·낙관적/비관적 락 정합성은 Spring Data JPA가 담당하고, 대시보드 차트·WBS 간트·Closure 트리·통합 검색 등 복합 읽기는 MyBatis XML `<constructor>` 매핑으로 단일 쿼리 최적화합니다.
- 순환·XSS·에코 차단 무결성: 블로킹 의존성 BFS 사이클 차단, Closure Table 서브트리 순환 차단, TipTap JSON AST 화이트리스트 검증, GitHub Webhook HMAC-SHA256 상수 시간 검증 및 코멘트 에코 마커(`<!-- nexus-comment-id:... -->`) 차단을 적용했습니다.
- 심층 보안 방어 & 4계층 QA: Refresh Token Rotation·재사용 탐지·서버 로그아웃·Rate Limit(429)·보안 헤더·SSE/활동로그 ACL 격리·첨부파일 Magic Byte/500MB 쿼터를 적용하고, 보안 통합 테스트·IntelliJ HTTP QA·GitHub Actions CI를 갖췄습니다.

---

## Stacks & 실행환경

### Stacks

| 영역 | 기술 스택 |
| :--- | :--- |
| Backend | Java 17, Spring Boot 3.3.3, Spring Security (JJWT 0.12.5, BCrypt), Spring Data JPA (Hibernate), MyBatis 3.0.3, Flyway |
| Rich Text & Crypto | Jackson AST Validator (TipTap JSON Whitelist), AES-256-GCM 자격 증명 암호화, HMAC-SHA256 Webhook 서명 검증 |
| Database | PostgreSQL 16 (`local` 프로필 + `pg_trgm` GIN 인덱스), H2 Database PostgreSQL Mode (`local-h2` / `test` 프로필) |
| Frontend | React 18.3, TypeScript 5.6, Vite 5.4, Tailwind CSS 3.4, TanStack React Query 5.62, dnd-kit, TipTap 2.10, Axios, Lucide React |
| Test & Docs | JUnit 5, Spring Test / Spring Security Test, IntelliJ HTTP Client QA, GitHub Actions CI, OpenAPI / Swagger UI (SpringDoc 2.6.0) |

### 실행환경

```text
JDK 17 (Toolchain)
Spring Boot 3.3.3 + Gradle Multi-Module (7 Modules)
Node.js + Vite 5.4 (React 18 / TypeScript 5.6 / Tailwind CSS 3.4)
Docker Compose (PostgreSQL 16-alpine · pg_trgm Extension) 또는 H2 File DB
```

---

## 아키텍쳐 & 모듈 토폴로지

| 모듈 | 역할 | 소유 도메인 및 핵심 컴포넌트 |
| :--- | :--- | :--- |
| `platform-common` | 공통 코어 | 표준 `ApiResponse`, `GlobalExceptionHandler`, 도메인 이벤트(`IssueActivityEvent`, `IssueCommentCreatedEvent`), `AccessControlPort`, `AesGcmCryptoService`, `LexoRankCalculator`, `TipTapAstValidator`, `LocalStorageAdapter` |
| `module-workspace` | 인증 · RBAC | JWT `jti` 발급·Refresh Token Rotation/재사용 탐지·로그아웃·비밀번호 변경(`AuthService`), `JwtAuthenticationFilter`, 워크스페이스 및 멤버 초대/역할변경/제거(`WorkspaceService`, `ADMIN`/`MEMBER`/`VIEWER`) |
| `module-tracker` | 작업 · 차트 · 간트 | 프로젝트 채번 시퀀스, 커스텀 워크플로우 전이, 스프린트 생명주기, LexoRank 보드, 이슈 소프트 삭제(보관), 라벨/체크리스트/서브태스크/BFS 블로킹(`TaskEnhancementService`), 1단계 댓글/대댓글·소프트 삭제, 보고자/워처, 대시보드·WBS 간트(`DashboardService`) |
| `module-wiki` | 지식 베이스 | 스페이스(`SpaceService`), Closure Table 계층 트리(`PageService`), 상속 ACL 차단 카운트(`canAccessPage`), 낙관적 잠금 버전 히스토리·복원, 자동 임시저장 초안 |
| `module-link-search` | 그래프 · 검색 · 알림 | 이슈-문서 링크(`EntityLinkService`), `pg_trgm`/LIKE 통합 검색(`UnifiedSearchService`), 태스크별 최대 5개 첨부파일·Magic Byte 검증·500MB 쿼터(`AttachmentService`), ACL 필터링 활동로그, `@멘션`/워처 영구 알림함 및 수신자 한정 SSE 스트림(`PresenceService`, `NotificationService`) |
| `module-github` | GitHub 연동 | AES-GCM 암호화 PAT/Webhook Secret, 저장소/브랜치 경로 검증(`/repos/{owner}/{repo}`), HMAC-SHA256 서명 검증 및 `Delivery ID` 멱등성(`GithubWebhookService`), 역행 방지 상태 전이, PR 코멘트 동기화 및 `GithubOutboxRelayWorker`(최대 3회 비동기 재시도), 릴리즈 노트 자동 생성 |
| `platform-bootstrap` | 실행 · 마이그레이션 | `NexusWorkApplication`, Flyway 스키마 마이그레이션(`V1`~`V6`), `SecurityConfig`, `AuthRateLimitFilter`, `OpenApiConfig`, `DataSeeder` |
| `frontend` | SaaS 콘솔 (`5173`) | 다크 인디고/슬레이트 하이브리드 UI, 워크스페이스 온보딩, 멤버 관리 패널, 비밀번호 변경 모달, 대시보드 차트, 드래그앤드롭 보드, WBS 간트, TipTap 지식 에디터, SSE 지수 백오프 자동 재연결, GitHub 패널 |

<details>
<summary>열기 — 모듈러 모놀리스 & 이벤트/그래프 아키텍처 (Mermaid)</summary>
<div markdown="1">

```mermaid
flowchart LR
  UI["React SaaS Console (5173)"] --> SEC["SecurityConfig + RateLimit + JWT (8080)"]
  SEC --> WS["module-workspace (Auth / RBAC)"]
  SEC --> TRK["module-tracker (Board / WBS / Dashboard / Comment)"]
  SEC --> WIKI["module-wiki (Space / Closure Tree / ACL / Draft)"]
  SEC --> LNK["module-link-search (Link / Search / File / SSE / Notif)"]
  SEC --> GH["module-github (Webhook / PR / Commit / Release Note)"]

  WS -. "AccessControlPort" .- TRK
  WS -. "AccessControlPort" .- WIKI
  WS -. "AccessControlPort" .- LNK
  WS -. "AccessControlPort" .- GH

  TRK -- "IssueActivityEvent / IssueCommentCreatedEvent" --> LNK
  TRK -- "IssueCommentCreatedEvent (shareToGithub)" --> GH
  WIKI -- "PageSavedEvent / PageDeletedEvent" --> LNK
  GH -- "PR / Push / Comment Webhook" --> TRK
  GH -- "Auto Release Notes" --> WIKI

  TRK & WIKI & LNK & GH --> DB[("PostgreSQL 16 / H2 (Flyway V1~V6)")]
```

</div>
</details>

---

## API 명세서

백엔드 기동 후 Swagger UI에서 전체 OpenAPI 명세와 Bearer JWT 인증 테스트를 실행할 수 있습니다.
- Swagger UI: `http://localhost:8080/swagger-ui.html`
- Health Probe: `http://localhost:8080/actuator/health`

<details>
<summary>열기 — 도메인별 REST API 엔드포인트 요약</summary>
<div markdown="1">

| 도메인 | Method | URI (`/api/v1` 기준) | 설명 | 권한 |
| :--- | :---: | :--- | :--- | :--- |
| 인증 | `POST / GET / PATCH` | `/auth/register`, `/auth/login`, `/auth/refresh`, `/auth/logout`, `/auth/password`, `/auth/me` | 회원가입(영문+숫자 8~64자), 로그인, Refresh Rotation, 서버 로그아웃, 비밀번호 변경, 프로필 조회 | Public(Rate Limited) / Bearer JWT |
| 워크스페이스 | `GET / POST / PATCH / DELETE` | `/workspaces`, `/workspaces/{id}/members`, `/members/{userId}` | 워크스페이스 목록·생성, 멤버 초대·역할 변경·제거(마지막 `ADMIN` 보호) | Bearer / `VIEWER` / `ADMIN` |
| 프로젝트 · 스프린트 | `GET / POST` | `/workspaces/{id}/projects`, `/{projectId}/statuses`, `/sprints[/start\|close]` | 프로젝트·상태 컬럼 추가, 스프린트 생성·시작·종료 | `VIEWER` / `MEMBER` |
| 작업 · 댓글 · 워처 | `GET / POST / PATCH / DELETE` | `/workspaces/{id}/projects/{pId}/issues`, `/{issueId}[/move\|comments\|reporter\|watchers]` | 이슈 CRUD·이동·보관(소프트 삭제), 1단계 댓글/대댓글·소프트 삭제, 보고자·워처 관리 | `VIEWER` / `MEMBER` (보관: 보고자/`ADMIN`, 댓글삭제: 작성자/`ADMIN`) |
| 태스크 고도화 | `GET / POST / PATCH / DELETE` | `/workspaces/{id}/my-tasks`, `/projects/{pId}/labels`, `/checklists`, `/parent`, `/relations` | 내 작업 뷰, 라벨, 체크리스트, 서브태스크, 블로킹 의존성 | `VIEWER` / `MEMBER` |
| 대시보드 · 간트 | `GET` | `/workspaces/{id}/dashboard`, `/workspaces/{id}/wbs-gantt` | 담당자·상태·해결추이 통계 및 WBS 계층 간트 조회 | `VIEWER` |
| 지식 베이스 | `GET / POST / PUT / DELETE` | `/workspaces/{id}/spaces`, `/spaces/{sId}/pages/tree`, `/pages/{pId}[/move\|versions\|draft\|permissions]` | 스페이스, 트리 조회·이동, 버전 복원, 임시저장, 페이지 ACL | `VIEWER` / `MEMBER` + Page ACL |
| 링크 · 검색 · 알림 | `GET / POST / PATCH / DELETE` | `/workspaces/{id}/pages/{pId}/derive-issue`, `/links`, `/search`, `/attachments`, `/notifications`, `/events/stream` | 문서→이슈 파생, 통합 검색, 첨부(최대 5개), 알림함, SSE 구독 | `VIEWER` / `MEMBER` |
| GitHub 연동 | `GET / POST` | `/workspaces/{id}/github/integrations\|bindings\|release-notes`, `/webhooks/github/{bindingId}` | PAT/Webhook Secret 저장, 브랜치·PR 조회, 시뮬레이션, 릴리즈 노트, Webhook 수신 | `VIEWER` / `MEMBER` / HMAC-SHA256 |

</div>
</details>

---

## ERD · 데이터베이스 모델

Flyway 마이그레이션([V1](platform-bootstrap/src/main/resources/db/migration/common/V1__init_schema.sql) ~ [V6](platform-bootstrap/src/main/resources/db/migration/common/V6__security_and_lifecycle_enhancement.sql))과 방언별 인덱스([V2_h2](platform-bootstrap/src/main/resources/db/migration/h2/V2__h2_indexes.sql), [V2_postgresql](platform-bootstrap/src/main/resources/db/migration/postgresql/V2__pg_trgm_indexes.sql))로 PostgreSQL 16과 H2에서 동일한 스키마 정합성(`ddl-auto: validate`)을 유지합니다.

<details>
<summary>열기 — 도메인 ERD (Mermaid) 및 테이블 목록</summary>
<div markdown="1">

```mermaid
erDiagram
  NEXUS_USER ||--o{ WORKSPACE_MEMBER : joins
  NEXUS_USER ||--o{ AUTH_REFRESH_TOKEN : issues
  WORKSPACE ||--o{ WORKSPACE_MEMBER : has
  WORKSPACE ||--o{ TRACKER_PROJECT : contains
  WORKSPACE ||--o{ WIKI_SPACE : contains
  WORKSPACE ||--o{ GITHUB_INTEGRATION : configures
  WORKSPACE ||--o{ WORKSPACE_NOTIFICATION : dispatches

  TRACKER_PROJECT ||--|| TRACKER_PROJECT_SEQUENCE : numbers
  TRACKER_PROJECT ||--o{ TRACKER_WORKFLOW_STATUS : defines
  TRACKER_PROJECT ||--o{ TRACKER_SPRINT : plans
  TRACKER_PROJECT ||--o{ TRACKER_ISSUE : tracks
  TRACKER_ISSUE ||--o{ TRACKER_ISSUE_COMMENT : threads
  TRACKER_ISSUE ||--o{ TRACKER_ISSUE_CHECKLIST : verifies
  TRACKER_ISSUE ||--o{ TRACKER_ISSUE_WATCHER : watches
  TRACKER_ISSUE ||--o{ TRACKER_ISSUE_RELATION : blocks

  WIKI_SPACE ||--o{ WIKI_PAGE : organizes
  WIKI_PAGE ||--o{ WIKI_PAGE_CLOSURE : hierarchy
  WIKI_PAGE ||--o{ WIKI_PAGE_VERSION : snapshots
  WIKI_PAGE ||--o{ WIKI_PAGE_DRAFT : autosaves
  WIKI_PAGE ||--o{ WIKI_PAGE_PERMISSION : restricts

  GITHUB_INTEGRATION ||--o{ GITHUB_REPO_BINDING : binds
  GITHUB_REPO_BINDING ||--o{ GITHUB_PULL_REQUEST : syncs
  GITHUB_PULL_REQUEST ||--o{ GITHUB_PR_ISSUE_LINK : links
```

- 계정·워크스페이스: `nexus_user`, `auth_refresh_token`, `workspace`, `workspace_member`
- 작업 트래커: `tracker_project`, `tracker_project_sequence`, `tracker_workflow_status`, `tracker_workflow_transition`, `tracker_sprint`, `tracker_issue`, `tracker_issue_comment`, `tracker_label`, `tracker_issue_label`, `tracker_issue_checklist`, `tracker_issue_relation`, `tracker_issue_watcher`
- 지식 베이스: `wiki_space`, `wiki_page`, `wiki_page_closure`, `wiki_page_version`, `wiki_page_draft`, `wiki_page_permission`
- 그래프·첨부·알림: `entity_link`, `attachment`, `audit_activity_log`, `workspace_notification`
- GitHub 연동: `github_integration`, `github_repo_binding`, `github_pull_request`, `github_pr_issue_link`, `github_commit_link`, `github_branch_link`, `github_webhook_delivery`, `github_sync_outbox`

</div>
</details>

---

## 주요 기능

- 작업 트래커 & 칸반/백로그/WBS 간트: 비관적 락 기반 프로젝트별 채번(`NEXUS-1`~), 커스텀 워크플로우 전이 검증, LexoRank 보드 드래그앤드롭 재정렬, 보고자/`ADMIN` 권한 이슈 보관(소프트 삭제), 에픽-스토리-태스크-서브태스크 계층 기반 WBS Gantt-Chart 및 대시보드 통계 차트(담당자별 막대·도넛·일별 해결 추이)를 제공합니다.
- 태스크 고도화 & 협업 스레드: 라벨, 체크리스트, BFS 사이클 차단 블로킹 관계, 1단계 댓글/대댓글·작성자/ADMIN 권한 소프트 삭제, `@멘션` 자동완성, 보고자 변경 및 워처 구독 토글을 지원합니다.
- 첨부파일 & 실시간 알림: 태스크당 최대 5개 첨부파일 상한(비관적 잠금), 바이너리 Magic Byte 검증·업로더/`ADMIN` 삭제 제한·500MB 워크스페이스 쿼터를 적용하고, `@멘션`·워처 이벤트를 `workspace_notification` 영구 저장과 수신자 한정 SSE(`/events/stream`, 지수 백오프 자동 재연결) 토스트로 동시에 전달합니다.
- 인증 세션 & 워크스페이스 관리: JWT `jti` 기반 Refresh Token Rotation 및 재사용 탐지(전체 세션 즉시 폐기), 서버 로그아웃, 비밀번호 변경, IP 기반 Rate Limiting(429), 멤버 관리 패널(초대·역할 변경·제거)을 제공합니다.
- 지식 베이스(TipTap 에디터 & Closure 트리): 스페이스별 계층 트리 이동(사이클 차단), 상위 페이지 `VIEW`/`EDIT` ACL 상속 검사(활동 로그·프레즌스·검색 일관 적용), 버전 히스토리 비교·복원, 편집 프레즌스 하트비트 및 문서 내 작업 이슈 임베드·파생 생성을 제공합니다.
- GitHub 양방향 연동: AES-256-GCM 암호화 PAT/Secret 보관, 저장소/브랜치 경로 검증(`/repos/{owner}/{repo}`), HMAC-SHA256 상수 시간 서명 검증 및 Delivery ID 멱등성 제어, 스마트 커밋/PR 매핑 및 `DONE` 역행 방지 상태 전이, PR 코멘트 양방향 동기화(에코 마커 차단 + `github_sync_outbox` 실패 재시도 워커), 스프린트 릴리즈 노트 자동 생성을 지원합니다.

---

## 기술적 의사결정

<details>
<summary>열기 — 아키텍처·영속성·보안 핵심 의사결정 비교</summary>
<div markdown="1">

| 분류 | 선택한 기술 / 패턴 | 비교 및 선택 이유 |
| :--- | :--- | :--- |
| 영속성 전략 | JPA + MyBatis XML 하이브리드 | 엔티티 상태 전이와 낙관적/비관적 락 정합성은 JPA에 맡기고, 다중 조인 집계(대시보드, WBS, Closure 트리)는 N+1 없이 MyBatis `<constructor>` 불변 `record` 매핑으로 1회 조회합니다. |
| 보드/트리 정렬 | LexoRank 문자열 키 + 임계 재균형 | 정수형 `sort_order`는 카드 1건 이동 시 다수 행 UPDATE가 필요하지만, LexoRank(`between`)는 단일 행만 수정하며 문자열 길이 임계 도달 시에만 프로젝트 단위로 재균형합니다. |
| 지식 계층 구조 | Closure Table (`wiki_page_closure`) | 재귀 CTE 없이 `ancestor_id`/`descendant_id`/`depth` 단일 조인으로 브레드크럼, 서브트리 이동 사이클 차단, 조상 페이지 상속 ACL 검증을 DBMS 독립적으로 처리합니다. |
| 문서 XSS 방어 | TipTap JSON AST 화이트리스트 검증 | HTML 문자열을 직접 렌더링/저장하는 대신 `TipTapAstValidator`가 허용 노드(`workIssueEmbed`, `pageLink`, `mention` 등)와 안전 링크 스킴(`http`/`https`/`mailto`)만 통과시킵니다. |
| GitHub 보안·멱등 | AES-GCM + 상수 시간 HMAC + 에코 마커 | 외부 토큰/시크릿은 DB 평문 저장을 배제하고, Webhook 검증 시 `MessageDigest.isEqual`로 타이밍 공격을 방어하며 `<!-- nexus-comment-id:{id} -->` 마커로 PR 코멘트 무한 루프를 차단합니다. |
| 세션·보안 방어 | Refresh Rotation + 재사용 탐지 + Rate Limit | `auth_refresh_token`에 SHA-256 해시만 저장하고 폐기된 토큰 재사용 시 `@Transactional(noRollbackFor)`로 해당 사용자의 모든 활성 세션을 즉시 폐기합니다. 공개 인증/Webhook 경로에는 `AuthRateLimitFilter`(분당 30회, 429)와 보안 헤더(`DENY`/`nosniff`/`no-referrer`)를 적용했습니다. |
| 시크릿 분리 | `.env` + `spring.config.import` + `.gitignore` | 루트 `.env`를 `.gitignore`로 차단하고 `application.yml`이 `optional:file:.env[.properties]`를 로드하도록 구성해, 코드 저장소에 JWT·암호화 키·DB 비밀번호가 노출되지 않도록 격리했습니다. |

</div>
</details>

---

## 성능·동시성 최적화

<details>
<summary>1. 이슈 키 채번 및 태스크 5개 첨부파일 상한의 비관적 락(Pessimistic Lock) 원자 제어</summary>
<div markdown="1">

- 이슈 채번: [IssueService.java](module-tracker/src/main/java/com/nexuswork/tracker/service/IssueService.java)는 프로젝트 시퀀스 행을 `findByProjectIdForUpdate(projectId)`(`PESSIMISTIC_WRITE`)로 잠근 뒤 번호를 증가시켜 동시 생성 시 중복 이슈 키(`NEXUS-1` 등)를 원천 차단합니다.
- 첨부파일 5개 제한 & 고아 파일 롤백 정리: [AttachmentService.java](module-link-search/src/main/java/com/nexuswork/linksearch/service/AttachmentService.java)는 `enforceIssueAttachmentLimit()`로 대상 이슈에 배타 락을 건 뒤 개수를 검증하고, 파일 저장 후 트랜잭션이 롤백되면 `TransactionSynchronization.afterCompletion`에서 물리 파일을 즉시 삭제합니다.

```java
private void enforceIssueAttachmentLimit(Long workspaceId, Long issueId) {
    issueRepository.findByIdAndWorkspaceIdForUpdate(issueId, workspaceId)
            .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "대상 이슈를 찾을 수 없습니다."));

    long existingCount = attachmentRepository.countByWorkspaceIdAndEntityTypeAndEntityId(
            workspaceId, EntityType.ISSUE, issueId
    );
    if (existingCount >= MAX_ISSUE_ATTACHMENTS) {
        throw new BusinessException(ErrorCode.INVALID_INPUT, "태스크 하나당 첨부파일은 최대 5개까지 등록할 수 있습니다.");
    }
}
```

</div>
</details>

<details>
<summary>2. O(N) 1-Pass 댓글 스레드 조립 및 BFS 블로킹 의존성 사이클 차단</summary>
<div markdown="1">

- 댓글 스레드: [IssueService.java](module-tracker/src/main/java/com/nexuswork/tracker/service/IssueService.java)의 `listComments()`는 SQL 1회로 원댓글과 1단계 답글을 모두 조회한 뒤 `LinkedHashMap` 1-Pass 순회로 트리를 조립해 N+1 쿼리를 제거했습니다. 삭제된 원댓글이라도 유효한 답글이 남아 있으면 플레이스홀더(`"삭제된 댓글입니다."`)를 유지하고, 답글이 없으면 목록에서 숨깁니다.
- 블로킹 사이클 차단: [TaskEnhancementService.java](module-tracker/src/main/java/com/nexuswork/tracker/service/TaskEnhancementService.java)의 `ensureNoBlockingCycle()`은 프로젝트 내 `BLOCKS` 간선을 인접 리스트로 구성해 `O(V+E)` BFS로 도달 가능성을 검사하여 순환 의존을 사전 차단합니다.

</div>
</details>

<details>
<summary>3. Closure Table 단일 조인 조상 ACL 검증 및 PostgreSQL Trigram GIN 인덱스</summary>
<div markdown="1">

- 상속 ACL 검사: [PageMapper.xml](module-wiki/src/main/resources/mapper/wiki/PageMapper.xml)의 `countBlockedAncestors`는 애플리케이션 재귀 조회 대신 `wiki_page_closure`와 `wiki_page_permission`의 `EXISTS`/`NOT EXISTS` 단일 SQL로 조상 페이지 제한 여부를 즉시 판별합니다.
- 통합 검색 인덱스: PostgreSQL 16 환경([V2__pg_trgm_indexes.sql](platform-bootstrap/src/main/resources/db/migration/postgresql/V2__pg_trgm_indexes.sql))에서는 `pg_trgm` GIN 인덱스로 이슈·문서 한국어 부분 일치 검색 성능을 확보하고, H2 환경([V2__h2_indexes.sql](platform-bootstrap/src/main/resources/db/migration/h2/V2__h2_indexes.sql))에서는 표준 B-Tree 인덱스로 자동 분기합니다.

</div>
</details>

<details>
<summary>4. GitHub Outbox 비트랜잭션 재시도 및 커밋 후 ACL 필터링 SSE 발행</summary>
<div markdown="1">

- Outbox 워커 분리: [GithubOutboxRelayWorker.java](module-github/src/main/java/com/nexuswork/github/service/GithubOutboxRelayWorker.java)는 `PENDING` 상태 실패 건을 조회해 DB 트랜잭션 밖에서 외부 GitHub API를 호출한 뒤, 결과 상태(`SENT` / 최대 3회 `FAILED`)만 `TransactionTemplate` 단기 트랜잭션으로 기록해 커넥션 풀 점유를 방지합니다.
- SSE 자원 보호 및 ACL 격리: [PresenceService.java](module-link-search/src/main/java/com/nexuswork/linksearch/service/PresenceService.java)는 사용자당 최대 5개의 SSE 연결 상한을 유지하고, [EntityLinkService.java](module-link-search/src/main/java/com/nexuswork/linksearch/service/EntityLinkService.java)의 활동 이벤트는 `afterCommit()` 시점에 `VIEW` 권한 보유 구독자에게만 전송합니다.

</div>
</details>

---

## 트러블슈팅

<details>
<summary>1. MyBatis &lt;constructor&gt; 매핑에서 javaType="long" 사용 시 NoSuchMethodException 발생</summary>
<div markdown="1">

- [문제 상황 & 원인]
  - Java `record` DTO(예: `IssueSummaryResponse(..., long commentCount, long version, Instant updatedAt)`)를 MyBatis `<constructor>`로 매핑할 때 `<arg javaType="long"/>`으로 지정했으나, 기동 시 `DataSeeder`에서 `NoSuchMethodException: ...<init>(..., java.lang.Long, java.lang.Long, java.time.Instant)`가 발생했습니다.
  - MyBatis `TypeAliasRegistry`에서 `long`, `int`, `boolean`은 원시 타입이 아닌 래퍼 타입(`java.lang.Long`, `java.lang.Integer`, `java.lang.Boolean`) 별칭이며, 원시 타입 생성자 매칭에는 `_long`, `_int`, `_boolean` 별칭이 필요합니다.
- [해결 과정]
  - 전 모듈의 7개 MyBatis XML 매퍼(21개 `<resultMap>` 생성자 정의)를 Java `record` 시그니처와 1:1 전수 대조해 원시 타입 컬럼 전체를 `_long`, `_int`, `_boolean`으로 통일했습니다(`MYBATIS_MISMATCHES=0` 검증).

</div>
</details>

<details>
<summary>2. 신규 회원가입 직후 빈 화면 및 무응답 버튼(Dead Click) 현상</summary>
<div markdown="1">

- [문제 상황 & 원인]
  - 회원가입(`POST /api/v1/auth/register`)으로 생성된 신규 계정은 소속 워크스페이스가 0개(`GET /api/v1/workspaces -> []`)인 상태인데, 기존 [WorkspaceShell.tsx](frontend/src/pages/WorkspaceShell.tsx)가 모든 화면과 액션 모달을 `workspaceId > 0` 조건으로 숨기고 워크스페이스 생성 UI도 제공하지 않아 로그인 직후 빈 화면이 노출되었습니다.
- [해결 과정]
  - 소속 워크스페이스가 0개일 때 즉시 생성 가능한 온보딩 카드, 로딩/API 에러 복구 UI, 프로젝트 0개 상태의 `보드`/`백로그` 빈 화면 안내, 미선택 상태 버튼 비활성 가드를 추가했습니다.

</div>
</details>

<details>
<summary>3. GitHub 양방향 코멘트 동기화 무한 에코 루프 및 TipTap XSS 차단</summary>
<div markdown="1">

- [문제 상황 & 원인]
  - NexusWork 댓글을 GitHub PR 코멘트로 전파한 뒤, GitHub가 다시 Webhook(`issue_comment`)을 발송하면 동일 코멘트가 재등록되는 에코 루프가 발생할 수 있습니다.
- [해결 과정]
  - [GithubCommentSyncService.java](module-github/src/main/java/com/nexuswork/github/service/GithubCommentSyncService.java)에서 아웃바운드 본문에 `<!-- nexus-comment-id:{id} -->` 마커를 삽입하고, [GithubWebhookService.java](module-github/src/main/java/com/nexuswork/github/service/GithubWebhookService.java) 인바운드 시 정규식과 `(external_source, external_comment_id)` 유니크 인덱스로 2중 중복 차단했습니다.

</div>
</details>

<details>
<summary>4. GitHub REST 경로 %2F 인코딩 결함 및 동일 초 JWT Refresh Token 충돌 방지</summary>
<div markdown="1">

- [문제 상황 & 원인]
  - `RestClient`의 `/repos/{repo}`에 `"owner/repo"`를 단일 변수로 바인딩하면 `/`가 `%2F`로 인코딩되어 실 GitHub API 호출 시 404 오류가 발생하며, 경로 검증 부재 시 `../` Path Injection 위험이 있었습니다.
  - 또한 Refresh Token을 DB 유니크 해시로 관리할 때 동일 초(`iat`/`exp` 초 단위)에 연속 발급되면 같은 JWT 문자열이 생성되어 유니크 제약 충돌이 발생할 수 있습니다.
- [해결 과정]
  - [RestClientGithubApiClient.java](module-github/src/main/java/com/nexuswork/github/client/RestClientGithubApiClient.java)에서 저장소/브랜치 정규식 검증 및 `..` 차단 후 `/repos/{owner}/{repo}`로 분리 바인딩했고, [JwtTokenProvider.java](module-workspace/src/main/java/com/nexuswork/workspace/security/JwtTokenProvider.java)에 `UUID` 기반 `jti` 클레임을 추가해 전역 고유성을 확보했습니다.

</div>
</details>

---

## 실행 방법 · 테스트 가이드

### 1. 사전 준비 (환경 변수 & 프론트엔드 의존성)

1. 프로젝트 루트에서 [.env.example](.env.example)을 `.env`로 복사하고 시크릿과 DB 정보를 설정합니다.
   ```env
   NEXUS_JWT_SECRET=<32바이트_이상_랜덤_시크릿>
   NEXUS_CRYPTO_KEY=<32바이트_이상_AES_마스터_키>
   NEXUS_DB_NAME=nexus_workspace
   NEXUS_DB_USER=nexus_admin
   NEXUS_DB_PASSWORD=<강력한_로컬_비밀번호>
   ```
2. 최초 1회 프론트엔드 패키지를 설치합니다 (`cd frontend; npm install`).
3. 개인 JDK 경로(`org.gradle.java.home`)가 다른 PC에서 열 경우 저장소 [gradle.properties](gradle.properties) 대신 IntelliJ Gradle JVM 설정 또는 사용자 홈 `~/.gradle/gradle.properties`에서 조정하세요.

### 2. IntelliJ IDEA 일괄 구동 (`AllInOneNexusH2` / `AllInOneNexus`)

1. IntelliJ IDEA에서 `nexuswork` 루트 폴더를 엽니다.
2. 상단 Run Configuration에서 실행 구성을 선택해 실행합니다.
   - H2 파일 DB 즉시 실행: [AllInOneNexusH2.xml](.idea/runConfigurations/AllInOneNexusH2.xml) (`local-h2` 백엔드 `:8080` + Vite 프론트엔드 `:5173` 동시 실행)
   - Docker PostgreSQL 실행: [AllInOneNexus.xml](.idea/runConfigurations/AllInOneNexus.xml) (Docker Desktop 실행 상태에서 PostgreSQL 16 + `pg_trgm` 자동 기동)
3. 접속 및 데모 계정:
   - 웹 콘솔: `http://localhost:5173`
   - Swagger UI: `http://localhost:8080/swagger-ui.html`
   - 시드 계정 (`DataSeeder`, 비밀번호 `nexus1234!`): `alice@nexuswork.local` (`ADMIN`), `bob@nexuswork.local` (`MEMBER`)

### 3. 테스트 구성 및 실행 방법

- 백엔드 전체 단위·통합·보안 테스트 13종(단위 테스트 9종 + SpringBoot 통합 테스트 4종, [SecurityHardeningIntegrationTest.java](platform-bootstrap/src/test/java/com/nexuswork/SecurityHardeningIntegrationTest.java) 포함): IntelliJ Run Configuration [NexusAllTests.xml](.idea/runConfigurations/NexusAllTests.xml) 또는 아래 명령으로 실행할 수 있습니다.
  ```powershell
  .\gradlew.bat test --console=plain
  ```
- API E2E·보안 QA 시나리오: 백엔드 기동 후 IntelliJ HTTP Client로 [nexuswork-e2e-qa.http](qa/nexuswork-e2e-qa.http)를 순차 실행해 보안 헤더, Refresh Rotation/재사용 401, 이슈 보관 404, 약한 비밀번호 400, 서버 로그아웃 200을 검증합니다.
- 프론트엔드 타입 검사 및 프로덕션 빌드: `frontend` 디렉터리에서 `npm run build` (`tsc -b && vite build`) 통과 확인 (`1818 modules transformed`, `TipTapWikiEditor.tsx` `TS2345` 해소 완료).
- CI 자동화: [ci.yml](.github/workflows/ci.yml)을 통해 `main` 푸시 및 PR 시 백엔드 Gradle 테스트와 프론트엔드 프로덕션 빌드를 자동 검증합니다.
