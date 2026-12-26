package com.nexuswork.common.util;

import com.nexuswork.common.error.BusinessException;
import com.nexuswork.common.error.ErrorCode;
import java.util.ArrayList;
import java.util.List;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: O(L) 시간 복잡도로 칸반 보드·백로그·문서 트리의 사전순 정렬 키(LexoRank)를 계산하고 리밸런싱한다.
 */
public final class LexoRankCalculator {

    public static final int REBALANCE_THRESHOLD = 48;
    private static final int ALPHABET_SIZE = 26;
    private static final int MID_CHAR_OFFSET = 13;

    private LexoRankCalculator() {
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 이전 순위(prev)와 다음 순위(next) 사이에 위치하는 새로운 순위 문자열을 O(L)로 계산한다.
     */
    public static String between(String prev, String next) {
        if (prev != null) {
            validateRank(prev);
        }
        if (next != null) {
            validateRank(next);
        }
        if (prev != null && next != null && prev.compareTo(next) >= 0) {
            throw new BusinessException(ErrorCode.INVALID_RANK_RANGE, "이전 순위가 다음 순위보다 크거나 같습니다.");
        }

        String left = (prev == null) ? "a" : prev;
        StringBuilder result = new StringBuilder();
        boolean upperOpen = (next == null);
        int index = 0;

        while (true) {
            int p = (index < left.length()) ? (left.charAt(index) - 'a') : 0;
            int n = (!upperOpen && index < next.length()) ? (next.charAt(index) - 'a') : ALPHABET_SIZE;

            if (p == n) {
                result.append((char) ('a' + p));
                index++;
                continue;
            }
            if (n - p == 1) {
                result.append((char) ('a' + p));
                // Once branching on the smaller prefix, the upper bound becomes open for trailing digits.
                upperOpen = true;
                index++;
                continue;
            }
            int mid = p + ((n - p) / 2);
            result.append((char) ('a' + mid));
            break;
        }
        return result.toString();
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 균일한 간격의 순위 문자열 N개를 생성하여 키 길이 비대화 시 리밸런싱에 사용한다.
     */
    public static List<String> generateBalancedRanks(int count) {
        if (count < 0) {
            throw new BusinessException(ErrorCode.INVALID_RANK_RANGE);
        }
        if (count == 0) {
            return List.of();
        }

        List<String> ranks = new ArrayList<>(count);
        long maxUnique = 24L * ALPHABET_SIZE * ALPHABET_SIZE * ALPHABET_SIZE * ALPHABET_SIZE * 24L;
        if (count >= maxUnique) {
            throw new BusinessException(ErrorCode.INVALID_RANK_RANGE, "리밸런싱 가능 최대 항목 수를 초과했습니다.");
        }
        long step = Math.max(1L, maxUnique / (count + 1L));

        for (int i = 1; i <= count; i++) {
            long value = step * i;
            int d5 = (int) (value % 24);
            value /= 24;
            int d4 = (int) (value % ALPHABET_SIZE);
            value /= ALPHABET_SIZE;
            int d3 = (int) (value % ALPHABET_SIZE);
            value /= ALPHABET_SIZE;
            int d2 = (int) (value % ALPHABET_SIZE);
            value /= ALPHABET_SIZE;
            int d1 = (int) (value % ALPHABET_SIZE);
            value /= ALPHABET_SIZE;
            int d0 = (int) (value % 24);

            ranks.add(new String(new char[]{
                    (char) ('b' + d0),
                    (char) ('a' + d1),
                    (char) ('a' + d2),
                    (char) ('a' + d3),
                    (char) ('a' + d4),
                    (char) ('b' + d5)
            }));
        }
        return List.copyOf(ranks);
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 생성된 순위 키의 길이가 리밸런싱 임계치에 도달했는지 확인한다.
     */
    public static boolean needsRebalance(String rank) {
        return rank != null && rank.length() >= REBALANCE_THRESHOLD;
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 순위 문자열이 알파벳 소문자 범위이며 끝자리 'a' 불변식을 만족하는지 검증한다.
     */
    public static void validateRank(String rank) {
        if (rank == null || rank.isEmpty() || rank.length() > 128) {
            throw new BusinessException(ErrorCode.INVALID_RANK_RANGE, "순위 키 길이가 유효하지 않습니다.");
        }
        for (int i = 0; i < rank.length(); i++) {
            char ch = rank.charAt(i);
            if (ch < 'a' || ch > 'z') {
                throw new BusinessException(ErrorCode.INVALID_RANK_RANGE, "순위 키에 허용되지 않은 문자가 포함되어 있습니다.");
            }
        }
        if (rank.charAt(rank.length() - 1) == 'a') {
            throw new BusinessException(ErrorCode.INVALID_RANK_RANGE, "순위 키는 'a'로 끝날 수 없습니다.");
        }
    }

    /**
     * Date: 2026-11-17
     * Author: Antigravity
     * Purpose: 비어 있는 목록의 최초 기본 순위 키를 반환한다.
     */
    public static String initialRank() {
        return String.valueOf((char) ('a' + MID_CHAR_OFFSET));
    }
}
