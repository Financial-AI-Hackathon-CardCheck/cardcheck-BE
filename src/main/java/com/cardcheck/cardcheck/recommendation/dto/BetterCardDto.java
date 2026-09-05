package com.cardcheck.cardcheck.recommendation.dto;

import java.math.BigDecimal;

/** 특정 카테고리에서 보유 카드보다 유리한 카탈로그 카드 정보. */
public record BetterCardDto(
        String cardName,
        BigDecimal expectedDiscount
) {
}
