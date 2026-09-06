package com.cardcheck.cardcheck.recommendation.dto;

import java.math.BigDecimal;

/**
 * 월 한도(monthlyCap)가 있는 혜택 중, 이번 달 안에 다 못 쓰면 소멸되는 남은 한도를 안내한다.
 * 실적 조건을 채우지 못해 할인이 0원인 경우는 애초에 받는 혜택이 없어 소멸 개념이 의미 없으므로 대상에서 제외한다.
 */
public record ExpiringBenefitDto(
        String cardName,
        Long monthlyCap,
        BigDecimal used,
        BigDecimal remaining,
        int daysLeftInMonth
) {
}
