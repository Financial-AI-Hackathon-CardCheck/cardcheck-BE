package com.cardcheck.cardcheck.recommendation.dto;

import java.math.BigDecimal;

/**
 * categoryAllocations 중 minSpendProgress.achieved가 false인 카테고리들 중 remaining이 가장 작은,
 * 즉 실적 조건을 채우기까지 가장 가까운 카테고리 하나를 안내하는 요약 정보. 해당하는 카테고리가 없으면 null.
 */
public record NextMilestoneDto(
        String category,
        String cardName,
        BigDecimal remaining
) {
}
