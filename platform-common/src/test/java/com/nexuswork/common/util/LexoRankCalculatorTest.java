package com.nexuswork.common.util;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.nexuswork.common.error.BusinessException;
import com.nexuswork.common.error.ErrorCode;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Date: 2026-11-17
 * Author: Antigravity
 * Purpose: LexoRank 문자열 정렬 키 계산의 경계값, 분기 불변식 및 리밸런싱 단조 증가를 검증한다.
 */
class LexoRankCalculatorTest {

    @Test
    void between_handlesNullBoundsAndAdjacentStrings() {
        String first = LexoRankCalculator.between(null, null);
        String beforeB = LexoRankCalculator.between(null, "b");
        String afterZ = LexoRankCalculator.between("z", null);
        String midAdjacent = LexoRankCalculator.between("ab", "ac");
        String divergedBranch = LexoRankCalculator.between("abz", "acb");
        String narrowSuffix = LexoRankCalculator.between("ab", "abb");

        assertThat(first).isEqualTo("n");
        assertThat(beforeB).isLessThan("b");
        assertThat(afterZ).isGreaterThan("z");
        assertThat(midAdjacent).isGreaterThan("ab").isLessThan("ac");
        assertThat(divergedBranch).isGreaterThan("abz").isLessThan("acb");
        assertThat(narrowSuffix).isGreaterThan("ab").isLessThan("abb");
        assertThat(List.of(beforeB, afterZ, midAdjacent, divergedBranch, narrowSuffix))
                .allSatisfy(rank -> assertThat(rank.endsWith("a")).isFalse());
    }

    @Test
    void between_rejectsReversedOrMalformedRanks() {
        assertThatThrownBy(() -> LexoRankCalculator.between("ac", "ab"))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.INVALID_RANK_RANGE);

        assertThatThrownBy(() -> LexoRankCalculator.between("ab", "ab"))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.INVALID_RANK_RANGE);

        assertThatThrownBy(() -> LexoRankCalculator.between("ba", "c"))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.INVALID_RANK_RANGE);
    }

    @Test
    void generateBalancedRanks_producesStrictlyIncreasingValidKeys() {
        List<String> ranks = LexoRankCalculator.generateBalancedRanks(250);

        assertThat(ranks).hasSize(250);
        for (int i = 0; i < ranks.size(); i++) {
            LexoRankCalculator.validateRank(ranks.get(i));
            if (i > 0) {
                assertThat(ranks.get(i)).isGreaterThan(ranks.get(i - 1));
            }
        }
    }

    @Test
    void needsRebalance_checksThresholdBoundary() {
        assertThat(LexoRankCalculator.needsRebalance("b".repeat(47))).isFalse();
        assertThat(LexoRankCalculator.needsRebalance("b".repeat(48))).isTrue();
    }
}
