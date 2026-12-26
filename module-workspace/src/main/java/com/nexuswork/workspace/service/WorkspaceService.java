package com.nexuswork.workspace.service;

import com.nexuswork.common.error.BusinessException;
import com.nexuswork.common.error.ErrorCode;
import com.nexuswork.common.security.AccessControlPort;
import com.nexuswork.common.security.WorkspaceRole;
import com.nexuswork.workspace.domain.UserEntity;
import com.nexuswork.workspace.domain.WorkspaceEntity;
import com.nexuswork.workspace.domain.WorkspaceMemberEntity;
import com.nexuswork.workspace.dto.AddWorkspaceMemberRequest;
import com.nexuswork.workspace.dto.CreateWorkspaceRequest;
import com.nexuswork.workspace.dto.WorkspaceMemberResponse;
import com.nexuswork.workspace.dto.WorkspaceSummaryResponse;
import com.nexuswork.workspace.mapper.WorkspaceQueryMapper;
import com.nexuswork.workspace.repository.UserRepository;
import com.nexuswork.workspace.repository.WorkspaceMemberRepository;
import com.nexuswork.workspace.repository.WorkspaceRepository;
import java.util.List;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 워크스페이스 생성, 멤버 초대 및 권한 관리 비즈니스 로직을 처리한다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WorkspaceService {

    private final WorkspaceRepository workspaceRepository;
    private final WorkspaceMemberRepository memberRepository;
    private final UserRepository userRepository;
    private final WorkspaceQueryMapper workspaceQueryMapper;
    private final AccessControlPort accessControlPort;

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 신규 워크스페이스를 생성하고 생성자를 ADMIN 권한 멤버로 자동 등록한다.
     */
    @Transactional
    public WorkspaceSummaryResponse createWorkspace(Long userId, CreateWorkspaceRequest request) {
        String normalizedSlug = request.slug().trim().toLowerCase(Locale.ROOT);
        if (workspaceRepository.existsBySlug(normalizedSlug)) {
            throw new BusinessException(ErrorCode.DUPLICATE_RESOURCE, "이미 사용 중인 워크스페이스 슬러그입니다.");
        }

        WorkspaceEntity workspace = WorkspaceEntity.builder()
                .slug(normalizedSlug)
                .name(request.name().trim())
                .description(request.description())
                .ownerId(userId)
                .build();
        WorkspaceEntity saved = workspaceRepository.save(workspace);

        WorkspaceMemberEntity ownerMember = WorkspaceMemberEntity.builder()
                .workspaceId(saved.getId())
                .userId(userId)
                .role(WorkspaceRole.ADMIN)
                .build();
        memberRepository.save(ownerMember);

        log.info("Workspace created: workspaceId={}, ownerId={}", saved.getId(), userId);
        return new WorkspaceSummaryResponse(
                saved.getId(),
                saved.getSlug(),
                saved.getName(),
                saved.getDescription(),
                WorkspaceRole.ADMIN,
                1L,
                saved.getCreatedAt()
        );
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 현재 사용자가 소속된 워크스페이스 목록을 단일 MyBatis 조인 쿼리로 조회한다.
     */
    @Transactional(readOnly = true)
    public List<WorkspaceSummaryResponse> getMyWorkspaces(Long userId) {
        return workspaceQueryMapper.selectWorkspacesByUserId(userId);
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 워크스페이스 멤버 목록을 권한 검증 후 조회한다.
     */
    @Transactional(readOnly = true)
    public List<WorkspaceMemberResponse> getMembers(Long workspaceId, Long actorId) {
        accessControlPort.requireWorkspaceRole(workspaceId, actorId, WorkspaceRole.VIEWER);
        return workspaceQueryMapper.selectMembersByWorkspaceId(workspaceId);
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: ADMIN 권한 검증 후 이메일 기반으로 기존 사용자를 워크스페이스 멤버로 추가한다.
     */
    @Transactional
    public WorkspaceMemberResponse addMember(Long workspaceId, Long actorId, AddWorkspaceMemberRequest request) {
        accessControlPort.requireWorkspaceRole(workspaceId, actorId, WorkspaceRole.ADMIN);

        String targetEmail = request.email().trim().toLowerCase(Locale.ROOT);
        UserEntity targetUser = userRepository.findByEmail(targetEmail)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "가입된 사용자를 찾을 수 없습니다."));

        if (memberRepository.existsByWorkspaceIdAndUserId(workspaceId, targetUser.getId())) {
            throw new BusinessException(ErrorCode.DUPLICATE_RESOURCE, "이미 워크스페이스에 소속된 멤버입니다.");
        }

        WorkspaceMemberEntity member = WorkspaceMemberEntity.builder()
                .workspaceId(workspaceId)
                .userId(targetUser.getId())
                .role(request.role())
                .build();
        WorkspaceMemberEntity saved = memberRepository.save(member);
        log.info("Member added to workspace: workspaceId={}, targetUserId={}, role={}",
                workspaceId, targetUser.getId(), request.role());

        return new WorkspaceMemberResponse(
                saved.getId(),
                targetUser.getId(),
                targetUser.getEmail(),
                targetUser.getDisplayName(),
                targetUser.getAvatarColor(),
                saved.getRole(),
                saved.getCreatedAt()
        );
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 워크스페이스 멤버 역할을 변경하며 마지막 ADMIN 강등을 차단한다.
     */
    @Transactional
    public WorkspaceMemberResponse updateMemberRole(
            Long workspaceId,
            Long actorId,
            Long targetUserId,
            WorkspaceRole newRole
    ) {
        accessControlPort.requireWorkspaceRole(workspaceId, actorId, WorkspaceRole.ADMIN);

        WorkspaceMemberEntity member = memberRepository.findByWorkspaceIdAndUserId(workspaceId, targetUserId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "워크스페이스 멤버를 찾을 수 없습니다."));

        if (member.getRole() == WorkspaceRole.ADMIN && newRole != WorkspaceRole.ADMIN) {
            long adminCount = memberRepository.countByWorkspaceIdAndRole(workspaceId, WorkspaceRole.ADMIN);
            if (adminCount <= 1L) {
                throw new BusinessException(ErrorCode.INVALID_INPUT, "최소 한 명의 ADMIN은 워크스페이스에 남아 있어야 합니다.");
            }
        }

        member.changeRole(newRole);
        UserEntity targetUser = userRepository.findById(targetUserId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
        log.info("Workspace member role updated: workspaceId={}, targetUserId={}, newRole={}",
                workspaceId, targetUserId, newRole);

        return new WorkspaceMemberResponse(
                member.getId(),
                targetUser.getId(),
                targetUser.getEmail(),
                targetUser.getDisplayName(),
                targetUser.getAvatarColor(),
                member.getRole(),
                member.getCreatedAt()
        );
    }

    /**
     * Date: 2026-12-26
     * Author: JaeHwan
     * Purpose: ADMIN 권한 확인 후 워크스페이스 멤버를 제거하며 마지막 ADMIN 제거는 차단한다.
     */
    @Transactional
    public void removeMember(Long workspaceId, Long actorId, Long targetUserId) {
        accessControlPort.requireWorkspaceRole(workspaceId, actorId, WorkspaceRole.ADMIN);

        WorkspaceMemberEntity member = memberRepository.findByWorkspaceIdAndUserId(workspaceId, targetUserId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "워크스페이스 멤버를 찾을 수 없습니다."));

        if (member.getRole() == WorkspaceRole.ADMIN) {
            long adminCount = memberRepository.countByWorkspaceIdAndRole(workspaceId, WorkspaceRole.ADMIN);
            if (adminCount <= 1L) {
                throw new BusinessException(ErrorCode.INVALID_INPUT, "최소 한 명의 ADMIN은 워크스페이스에 남아 있어야 합니다.");
            }
        }

        memberRepository.delete(member);
        log.info("Workspace member removed: workspaceId={}, actorId={}, targetUserId={}",
                workspaceId, actorId, targetUserId);
    }
}
