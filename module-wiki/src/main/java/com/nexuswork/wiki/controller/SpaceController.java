package com.nexuswork.wiki.controller;

import com.nexuswork.common.api.ApiResponse;
import com.nexuswork.common.security.SecurityUtils;
import com.nexuswork.wiki.dto.SpaceDtos.CreateSpaceRequest;
import com.nexuswork.wiki.dto.SpaceDtos.SpaceResponse;
import com.nexuswork.wiki.service.SpaceService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 지식 스페이스 생성 및 조회를 위한 REST 컨트롤러.
 */
@RestController
@RequestMapping("/api/v1/workspaces/{workspaceId}/spaces")
@RequiredArgsConstructor
public class SpaceController {

    private final SpaceService spaceService;

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 워크스페이스 내 스페이스 목록을 조회한다.
     */
    @GetMapping
    public ApiResponse<List<SpaceResponse>> listSpaces(@PathVariable Long workspaceId) {
        return ApiResponse.ok(spaceService.listSpaces(workspaceId, SecurityUtils.currentUserId()));
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 신규 스페이스를 생성한다.
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<SpaceResponse> createSpace(
            @PathVariable Long workspaceId,
            @Valid @RequestBody CreateSpaceRequest request
    ) {
        return ApiResponse.ok(spaceService.createSpace(workspaceId, SecurityUtils.currentUserId(), request));
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 단일 스페이스 상세 정보를 조회한다.
     */
    @GetMapping("/{spaceId}")
    public ApiResponse<SpaceResponse> getSpace(
            @PathVariable Long workspaceId,
            @PathVariable Long spaceId
    ) {
        return ApiResponse.ok(spaceService.getSpace(workspaceId, spaceId, SecurityUtils.currentUserId()));
    }
}
