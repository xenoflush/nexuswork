package com.nexuswork.workspace.controller;

import com.nexuswork.common.api.ApiResponse;
import com.nexuswork.common.security.SecurityUtils;
import com.nexuswork.workspace.dto.AuthResponse;
import com.nexuswork.workspace.dto.AuthResponse.UserProfileResponse;
import com.nexuswork.workspace.dto.ChangePasswordRequest;
import com.nexuswork.workspace.dto.LoginRequest;
import com.nexuswork.workspace.dto.RefreshTokenRequest;
import com.nexuswork.workspace.dto.RegisterRequest;
import com.nexuswork.workspace.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: 회원가입, 로그인, 토큰 재발급 및 내 프로필 조회 REST 엔드포인트를 제공한다.
 */
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 신규 사용자 계정을 생성하고 JWT를 반환한다.
     */
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ApiResponse.ok(authService.register(request));
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 이메일/비밀번호 로그인 요청을 처리하고 JWT를 발급한다.
     */
    @PostMapping("/login")
    public ApiResponse<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return ApiResponse.ok(authService.login(request));
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 리프레시 토큰으로 새로운 액세스·리프레시 토큰을 재발급한다.
     */
    @PostMapping("/refresh")
    public ApiResponse<AuthResponse> refresh(@Valid @RequestBody RefreshTokenRequest request) {
        return ApiResponse.ok(authService.refresh(request.refreshToken()));
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 현재 로그인한 사용자의 프로필 정보를 반환한다.
     */
    @GetMapping("/me")
    public ApiResponse<UserProfileResponse> me() {
        return ApiResponse.ok(authService.getProfile(SecurityUtils.currentUserId()));
    }

    /**
     * Date: 2026-12-26
     * Author: JaeHwan
     * Purpose: 현재 사용자의 리프레시 토큰을 서버에서 즉시 폐기하여 로그아웃한다.
     */
    @PostMapping("/logout")
    public ApiResponse<Void> logout(@RequestBody(required = false) RefreshTokenRequest request) {
        String refreshToken = request != null ? request.refreshToken() : null;
        authService.logout(SecurityUtils.currentUserId(), refreshToken);
        return ApiResponse.ok();
    }

    /**
     * Date: 2026-12-26
     * Author: JaeHwan
     * Purpose: 현재 비밀번호를 검증하고 신규 비밀번호로 변경한다.
     */
    @PatchMapping("/password")
    public ApiResponse<Void> changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        authService.changePassword(SecurityUtils.currentUserId(), request);
        return ApiResponse.ok();
    }
}
