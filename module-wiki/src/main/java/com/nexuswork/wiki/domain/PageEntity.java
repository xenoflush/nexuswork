package com.nexuswork.wiki.domain;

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
 * Purpose: TipTap JSON AST 본문, 검색용 평문, 버전 번호 및 LexoRank 정렬 순서를 보관하는 위키 페이지 엔티티.
 */
@Getter
@Entity
@Table(name = "wiki_page")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PageEntity extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "workspace_id", nullable = false)
    private Long workspaceId;

    @Column(name = "space_id", nullable = false)
    private Long spaceId;

    @Column(name = "parent_id")
    private Long parentId;

    @Column(nullable = false, length = 255)
    private String title;

    @Column(name = "content_json", nullable = false, columnDefinition = "TEXT")
    private String contentJson;

    @Column(name = "plain_text", nullable = false, columnDefinition = "TEXT")
    private String plainText;

    @Column(name = "rank_key", nullable = false, length = 128)
    private String rankKey;

    @Column(name = "version_no", nullable = false)
    private int versionNo;

    @Column(name = "created_by", nullable = false)
    private Long createdBy;

    @Column(name = "updated_by", nullable = false)
    private Long updatedBy;

    @Column(nullable = false)
    private boolean archived;

    @Builder
    private PageEntity(
            Long workspaceId,
            Long spaceId,
            Long parentId,
            String title,
            String contentJson,
            String plainText,
            String rankKey,
            int versionNo,
            Long createdBy,
            Long updatedBy,
            boolean archived
    ) {
        this.workspaceId = workspaceId;
        this.spaceId = spaceId;
        this.parentId = parentId;
        this.title = title;
        this.contentJson = contentJson;
        this.plainText = plainText;
        this.rankKey = rankKey;
        this.versionNo = versionNo;
        this.createdBy = createdBy;
        this.updatedBy = updatedBy;
        this.archived = archived;
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 페이지 제목과 정규화된 AST 본문·평문을 갱신하고 버전 번호를 1 증가시킨다.
     */
    public void updateContent(String newTitle, String newContentJson, String newPlainText, Long actorId) {
        title = newTitle;
        contentJson = newContentJson;
        plainText = newPlainText;
        updatedBy = actorId;
        versionNo = versionNo + 1;
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 트리 내 위치 이동 시 상위 페이지와 정렬 키를 갱신한다.
     */
    public void movePosition(Long newParentId, String newRankKey, Long actorId) {
        parentId = newParentId;
        rankKey = newRankKey;
        updatedBy = actorId;
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 형제 페이지 정렬 키 리밸런싱 시 새로운 순위 키를 반영한다.
     */
    public void assignRankKey(String newRankKey) {
        rankKey = newRankKey;
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 페이지를 보관(소프트 삭제) 처리한다.
     */
    public void archive(Long actorId) {
        archived = true;
        updatedBy = actorId;
    }
}
