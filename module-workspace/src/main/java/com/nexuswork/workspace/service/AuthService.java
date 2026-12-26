package com.nexuswork.workspace.service;

import com.nexuswork.common.error.BusinessException;
import com.nexuswork.common.error.ErrorCode;
import com.nexuswork.common.security.AuthenticatedUser;
import com.nexuswork.workspace.domain.RefreshTokenEntity;
import com.nexuswork.workspace.domain.UserEntity;
import com.nexuswork.workspace.dto.AuthResponse;
import com.nexuswork.workspace.dto.AuthResponse.UserProfileResponse;
import com.nexuswork.workspace.dto.ChangePasswordRequest;
import com.nexuswork.workspace.dto.LoginRequest;
import com.nexuswork.workspace.dto.RegisterRequest;
import com.nexuswork.workspace.repository.RefreshTokenRepository;
import com.nexuswork.workspace.repository.UserRepository;
import com.nexuswork.workspace.security.JwtTokenProvider;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 사용자 회원가입, 비밀번호 검증 로그인 및 JWT 토큰 재발급 비즈니스 로직을 수행한다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private static final List<String> AVATAR_PALETTE = List.of(
            "#4F46E5", "#7C3AED", "#0891B2", "#059669", "#D97706", "#E11D48"
    );

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 이메일 중복을 검사하고 BCrypt 해시로 신규 사용자를 등록한 뒤 토큰을 발급한다.
     */
    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new BusinessException(ErrorCode.DUPLICATE_RESOURCE, "이미 사용 중인 이메일입니다.");
        }

        String avatarColor = AVATAR_PALETTE.get(Math.floorMod(normalizedEmail.hashCode(), AVATAR_PALETTE.size()));
        UserEntity user = UserEntity.builder()
                .email(normalizedEmail)
                .passwordHash(passwordEncoder.encode(request.password()))
                .displayName(request.displayName().trim())
                .avatarColor(avatarColor)
                .active(true)
                .build();

        UserEntity saved = userRepository.save(user);
        log.info("User registered: userId={}", saved.getId());
        return issueTokens(saved);
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 이메일과 비밀번호를 검증하고 활성 계정이면 JWT 토큰 쌍을 발급한다.
     */
    @Transactional
    public AuthResponse login(LoginRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);
        UserEntity user = userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_CREDENTIALS));

        if (!user.isActive() || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            log.warn("Failed login attempt: userId={}", user.getId());
            throw new BusinessException(ErrorCode.INVALID_CREDENTIALS);
        }

        log.info("User logged in: userId={}", user.getId());
        return issueTokens(user);
    }

    /**
     * Date: 2026-12-26
     * Author: JaeHwan
     * Purpose: Refresh Token Rotation을 수행하고 이미 폐기된 토큰 재사용 감지 시 해당 사용자의 모든 활성 세션을 즉시 폐기한다.
     */
    @Transactional(noRollbackFor = BusinessException.class)
    public AuthResponse refresh(String refreshToken) {
        AuthenticatedUser parsed = jwtTokenProvider.parseRefreshToken(refreshToken);
        if (parsed == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "유효하지 않거나 만료된 리프레시 토큰입니다.");
        }

        Instant now = Instant.now();
        String tokenHash = hashToken(refreshToken);
        RefreshTokenEntity stored = refreshTokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED, "유효하지 않거나 만료된 리프레시 토큰입니다."));

        if (stored.isRevoked()) {
            log.warn("Refresh token reuse detected; revoking all active sessions: userId={}", parsed.userId());
            refreshTokenRepository.revokeAllActiveByUserId(parsed.userId(), now);
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "재사용된 리프레시 토큰이 감지되어 모든 세션이 만료되었습니다.");
        }

        if (stored.getExpiresAt().isBefore(now)) {
            stored.revoke(now);
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "만료된 리프레시 토큰입니다.");
        }

        UserEntity user = userRepository.findById(parsed.userId())
                .filter(UserEntity::isActive)
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));

        stored.revoke(now);
        refreshTokenRepository.flush();
        return issueTokens(user);
    }

    /**
     * Date: 2026-12-26
     * Author: JaeHwan
     * Purpose: 서버 측 로그아웃 처리로 사용자의 모든 활성 리프레시 토큰을 즉시 폐기한다.
     */
    @Transactional
    public void logout(Long userId, String refreshToken) {
        Instant now = Instant.now();
        if (refreshToken != null && !refreshToken.isBlank()) {
            String tokenHash = hashToken(refreshToken.trim());
            refreshTokenRepository.findByTokenHash(tokenHash)
                    .filter(token -> token.getUserId().equals(userId))
                    .ifPresent(token -> token.revoke(now));
        } else {
            refreshTokenRepository.revokeAllActiveByUserId(userId, now);
        }
        log.info("User logged out: userId={}", userId);
    }

    /**
     * Date: 2026-12-26
     * Author: JaeHwan
     * Purpose: 현재 비밀번호를 재검증하고 새 비밀번호로 변경한 뒤 기존 모든 활성 리프레시 세션을 폐기한다.
     */
    @Transactional
    public void changePassword(Long userId, ChangePasswordRequest request) {
        UserEntity user = userRepository.findById(userId)
                .filter(UserEntity::isActive)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));

        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            log.warn("Password change failed due to wrong current password: userId={}", userId);
            throw new BusinessException(ErrorCode.INVALID_CREDENTIALS, "현재 비밀번호가 올바르지 않습니다.");
        }
        if (passwordEncoder.matches(request.newPassword(), user.getPasswordHash())) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "새 비밀번호는 기존 비밀번호와 달라야 합니다.");
        }

        user.changePasswordHash(passwordEncoder.encode(request.newPassword()));
        refreshTokenRepository.revokeAllActiveByUserId(userId, Instant.now());
        log.info("User password changed and active sessions revoked: userId={}", userId);
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 현재 인증 사용자의 공개 프로필 정보를 조회한다.
     */
    @Transactional(readOnly = true)
    public UserProfileResponse getProfile(Long userId) {
        UserEntity user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
        return toProfile(user);
    }

    private AuthResponse issueTokens(UserEntity user) {
        AuthenticatedUser principal = new AuthenticatedUser(
                user.getId(),
                user.getEmail(),
                user.getDisplayName()
        );
        String accessToken = jwtTokenProvider.generateAccessToken(principal);
        String refreshToken = jwtTokenProvider.generateRefreshToken(principal);
        Instant expiresAt = Instant.now().plusMillis(jwtTokenProvider.getRefreshExpirationMs());

        refreshTokenRepository.save(RefreshTokenEntity.builder()
                .userId(user.getId())
                .tokenHash(hashToken(refreshToken))
                .expiresAt(expiresAt)
                .build());
        return new AuthResponse(accessToken, refreshToken, toProfile(user));
    }

    private String hashToken(String rawToken) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm is unavailable", ex);
        }
    }

    private UserProfileResponse toProfile(UserEntity user) {
        return new UserProfileResponse(
                user.getId(),
                user.getEmail(),
                user.getDisplayName(),
                user.getAvatarColor()
        );
    }
}
