package com.cardcheck.cardcheck.recommendation.dto;

import java.math.BigDecimal;

/** 전체 카테고리 중 가장 유의미한 업그레이드 후보 카드 1개. */
public record UpgradeRecommendationDto(
        String cardName,
        String category,
        BigDecimal additionalDiscount
) {
}
