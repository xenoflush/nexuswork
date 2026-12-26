package com.nexuswork.workspace.domain;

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
 * Purpose: 플랫폼 사용자 계정 정보 및 인증 자격 증명(해시된 비밀번호)을 관리하는 엔티티.
 */
@Getter
@Entity
@Table(name = "nexus_user")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserEntity extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 150)
    private String email;

    @Column(name = "password_hash", nullable = false, length = 255)
    private String passwordHash;

    @Column(name = "display_name", nullable = false, length = 80)
    private String displayName;

    @Column(name = "avatar_color", nullable = false, length = 16)
    private String avatarColor;

    @Column(nullable = false)
    private boolean active;

    @Builder
    private UserEntity(String email, String passwordHash, String displayName, String avatarColor, boolean active) {
        this.email = email;
        this.passwordHash = passwordHash;
        this.displayName = displayName;
        this.avatarColor = avatarColor != null ? avatarColor : "#4F46E5";
        this.active = active;
    }

    /**
     * Date: 2026-12-26
     * Author: JaeHwan
     * Purpose: 비밀번호 변경 시 새 BCrypt 해시 값으로 교체한다.
     */
    public void changePasswordHash(String newPasswordHash) {
        passwordHash = newPasswordHash;
    }
}
