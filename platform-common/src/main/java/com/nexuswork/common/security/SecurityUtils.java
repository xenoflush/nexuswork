package com.nexuswork.common.security;

import com.nexuswork.common.error.BusinessException;
import com.nexuswork.common.error.ErrorCode;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: SecurityContext로부터 현재 인증된 사용자 정보를 안전하게 추출한다.
 */
public final class SecurityUtils {

    private SecurityUtils() {
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 현재 로그인한 사용자 주체를 반환하며 미인증 상태이면 401 예외를 발생시킨다.
     */
    public static AuthenticatedUser currentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        Object principal = authentication.getPrincipal();
        if (principal instanceof AuthenticatedUser user) {
            return user;
        }
        throw new BusinessException(ErrorCode.UNAUTHORIZED);
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 현재 로그인한 사용자의 PK 식별자를 반환한다.
     */
    public static Long currentUserId() {
        return currentUser().userId();
    }
}
