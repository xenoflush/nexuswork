package com.nexuswork.wiki.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 지식 스페이스 생성 요청 및 조회 응답 DTO 모음.
 */
public final class SpaceDtos {

    private SpaceDtos() {
    }

    public record CreateSpaceRequest(
            @NotBlank(message = "스페이스 키는 필수입니다.")
            @Pattern(regexp = "^[A-Z][A-Z0-9]{1,11}$", message = "스페이스 키는 영문 대문자 시작 2~12자 대문자/숫자여야 합니다.")
            String spaceKey,

            @NotBlank(message = "스페이스 이름은 필수입니다.")
            @Size(min = 2, max = 120)
            String name,

            @Size(max = 500)
            String description
    ) {
    }

    public record SpaceResponse(
            Long id,
            Long workspaceId,
            String spaceKey,
            String name,
            String description,
            Long ownerId,
            Instant createdAt
    ) {
    }
}
