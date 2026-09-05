package com.cardcheck.cardcheck.benefit.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * 카테고리별 혜택 한 건. LLM 파싱 결과와 저장 확정 요청에서 공통으로 쓰인다.
 * eligibleMerchants가 비어있으면 카테고리 전체에 할인이 제한 없이 적용됨을 의미한다.
 * 같은 category 값을 가진 항목이 여러 개 있을 수 있다(할인율/한도/실적조건/대상가맹점이 다른 별도 혜택).
 * minSpend는 이 항목에 적용되는 전월실적 조건(원 단위). 조건이 없으면 0.
 */
public record BenefitItem(
        String category,
        BigDecimal discountRate,
        Long monthlyCap,
        Long minSpend,
        List<String> eligibleMerchants
) {
}
