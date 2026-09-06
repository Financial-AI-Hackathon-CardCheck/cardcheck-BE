package com.cardcheck.cardcheck.recommendation.dto;

import java.math.BigDecimal;

/**
 * 카테고리별 소비 집계 + 보유 카드 중 최선의 선택 + (있다면) 더 유리한 카탈로그 카드.
 */
public record CategoryAllocationDto(
        String category,
        BigDecimal totalSpent,
        int transactionCount,
        String bestOwnedCard,
        BigDecimal expectedDiscount,
        MinSpendProgressDto minSpendProgress,
        ExpiringBenefitDto expiringBenefit,
        BetterCardDto betterCardAvailable
) {
}
