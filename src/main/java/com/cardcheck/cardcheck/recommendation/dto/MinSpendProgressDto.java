package com.cardcheck.cardcheck.recommendation.dto;

import java.math.BigDecimal;

/**
 * bestOwnedCard로 매칭된 혜택 규칙의 전월실적(minSpend) 진행 상황.
 * expectedDiscount가 0원일 때 "혜택이 없어서"인지 "실적을 못 채워서"인지 사용자에게 설명하기 위한 참고 정보다.
 * bestOwnedCard 자체가 없는(혜택 매칭이 안 된) 경우에는 실적 문제가 아니므로 이 값 전체가 null이 된다.
 */
public record MinSpendProgressDto(
        Long required,
        BigDecimal current,
        BigDecimal remaining,
        boolean achieved
) {
}
