package com.nexuswork.common.util;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: SQL LIKE 패턴 검색 시 사용자 입력 내 와일드카드 문자(%, _, \)로 인한 오매칭·성능 저하를 방어한다.
 */
public final class SearchSanitizer {

    private SearchSanitizer() {
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: LIKE ESCAPE '\' 구문과 함께 사용할 수 있도록 검색 키워드의 특수 문자를 이스케이프한다.
     */
    public static String escapeLikeKeyword(String keyword) {
        if (keyword == null) {
            return "";
        }
        return keyword.trim()
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
    }
}
