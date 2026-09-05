package com.cardcheck.cardcheck.benefit.dto;

import java.math.BigDecimal;

/**
 * 카테고리별 혜택 한 건. LLM 파싱 결과와 저장 확정 요청에서 공통으로 쓰인다.
 */
public record BenefitItem(
        String category,
        BigDecimal discountRate,
        Long monthlyCap
) {
}
