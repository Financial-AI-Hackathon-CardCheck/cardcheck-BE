package com.cardcheck.cardcheck.recommendation.dto;

import java.math.BigDecimal;

/**
 * 응답 최상위 요약: expiringBenefit이 있는 카테고리 중 daysLeftInMonth가 7일 이하로 임박한 것들만
 * remaining이 큰 순서로 정렬해 제공한다.
 */
public record UrgentExpiringBenefitDto(
        String category,
        String cardName,
        BigDecimal remaining,
        int daysLeftInMonth
) {
}
