package com.nexuswork.wiki.service;

import com.nexuswork.common.error.BusinessException;
import com.nexuswork.common.error.ErrorCode;
import com.nexuswork.common.security.AccessControlPort;
import com.nexuswork.common.security.WorkspaceRole;
import com.nexuswork.wiki.domain.SpaceEntity;
import com.nexuswork.wiki.dto.SpaceDtos.CreateSpaceRequest;
import com.nexuswork.wiki.dto.SpaceDtos.SpaceResponse;
import com.nexuswork.wiki.repository.SpaceRepository;
import java.util.List;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 지식 스페이스 생성 및 워크스페이스별 스페이스 목록 조회를 담당한다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SpaceService {

    private final SpaceRepository spaceRepository;
    private final AccessControlPort accessControlPort;

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 워크스페이스 내에 고유한 키를 갖는 신규 스페이스를 생성한다.
     */
    @Transactional
    public SpaceResponse createSpace(Long workspaceId, Long actorId, CreateSpaceRequest request) {
        accessControlPort.requireWorkspaceRole(workspaceId, actorId, WorkspaceRole.MEMBER);

        String normalizedKey = request.spaceKey().trim().toUpperCase(Locale.ROOT);
        if (spaceRepository.existsByWorkspaceIdAndSpaceKey(workspaceId, normalizedKey)) {
            throw new BusinessException(ErrorCode.DUPLICATE_RESOURCE, "이미 존재하는 스페이스 키입니다: " + normalizedKey);
        }

        SpaceEntity space = SpaceEntity.builder()
                .workspaceId(workspaceId)
                .spaceKey(normalizedKey)
                .name(request.name().trim())
                .description(request.description())
                .ownerId(actorId)
                .build();
        SpaceEntity saved = spaceRepository.save(space);
        log.info("Space created: workspaceId={}, spaceId={}, spaceKey={}",
                workspaceId, saved.getId(), saved.getSpaceKey());
        return toResponse(saved);
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 워크스페이스에 속한 스페이스 목록을 조회한다.
     */
    @Transactional(readOnly = true)
    public List<SpaceResponse> listSpaces(Long workspaceId, Long actorId) {
        accessControlPort.requireWorkspaceRole(workspaceId, actorId, WorkspaceRole.VIEWER);

        return spaceRepository.findByWorkspaceIdOrderByIdAsc(workspaceId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 단일 스페이스 상세 정보를 조회한다.
     */
    @Transactional(readOnly = true)
    public SpaceResponse getSpace(Long workspaceId, Long spaceId, Long actorId) {
        accessControlPort.requireWorkspaceRole(workspaceId, actorId, WorkspaceRole.VIEWER);

        SpaceEntity space = spaceRepository.findByIdAndWorkspaceId(spaceId, workspaceId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "스페이스를 찾을 수 없습니다."));
        return toResponse(space);
    }

    private SpaceResponse toResponse(SpaceEntity space) {
        return new SpaceResponse(
                space.getId(),
                space.getWorkspaceId(),
                space.getSpaceKey(),
                space.getName(),
                space.getDescription(),
                space.getOwnerId(),
                space.getCreatedAt()
        );
    }
}
