package com.nexuswork.workspace.service;

import com.nexuswork.common.error.BusinessException;
import com.nexuswork.common.error.ErrorCode;
import com.nexuswork.common.security.AuthenticatedUser;
import com.nexuswork.workspace.domain.UserEntity;
import com.nexuswork.workspace.dto.AuthResponse;
import com.nexuswork.workspace.dto.AuthResponse.UserProfileResponse;
import com.nexuswork.workspace.dto.LoginRequest;
import com.nexuswork.workspace.dto.RegisterRequest;
import com.nexuswork.workspace.repository.UserRepository;
import com.nexuswork.workspace.security.JwtTokenProvider;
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
            "#2563EB", "#7C3AED", "#059669", "#D97706", "#DC2626", "#0891B2"
    );

    private final UserRepository userRepository;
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

        String avatarColor = AVATAR_PALETTE.get(Math.abs(normalizedEmail.hashCode()) % AVATAR_PALETTE.size());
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
    @Transactional(readOnly = true)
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
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 유효한 리프레시 토큰으로부터 사용자 상태를 재검증하고 새 토큰 쌍을 발급한다.
     */
    @Transactional(readOnly = true)
    public AuthResponse refresh(String refreshToken) {
        AuthenticatedUser parsed = jwtTokenProvider.parseRefreshToken(refreshToken);
        if (parsed == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "유효하지 않거나 만료된 리프레시 토큰입니다.");
        }

        UserEntity user = userRepository.findById(parsed.userId())
                .filter(UserEntity::isActive)
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));

        return issueTokens(user);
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
        return new AuthResponse(accessToken, refreshToken, toProfile(user));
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
