package com.nexuswork.workspace.domain;

import com.nexuswork.common.domain.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Date: 2026-12-26
 * Author: JaeHwan
 * Purpose: Refresh Token Rotation 및 서버 측 로그아웃·재사용 탐지를 위해 SHA-256 해시 토큰 상태를 관리하는 엔티티.
 */
@Getter
@Entity
@Table(name = "auth_refresh_token")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RefreshTokenEntity extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "token_hash", nullable = false, unique = true, length = 64)
    private String tokenHash;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    @Builder
    private RefreshTokenEntity(Long userId, String tokenHash, Instant expiresAt) {
        this.userId = userId;
        this.tokenHash = tokenHash;
        this.expiresAt = expiresAt;
    }

    /**
     * Date: 2026-12-26
     * Author: JaeHwan
     * Purpose: 토큰이 폐기되었는지 여부를 반환한다.
     */
    public boolean isRevoked() {
        return revokedAt != null;
    }

    /**
     * Date: 2026-12-26
     * Author: JaeHwan
     * Purpose: 토큰을 현재 시각으로 즉시 폐기 처리한다.
     */
    public void revoke(Instant now) {
        if (revokedAt == null) {
            revokedAt = now;
        }
    }
}
