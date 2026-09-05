package com.cardcheck.cardcheck.benefit.dto;

import com.cardcheck.cardcheck.benefit.entity.CardBenefitRule;

import java.math.BigDecimal;
import java.util.List;

/** 특정 카테고리 혜택 필터링 조회 결과 (카드 + 해당 카테고리 혜택). */
public record CategoryBenefitResponse(
        Long cardProductId,
        String organization,
        String productName,
        Long minSpend,
        String category,
        BigDecimal discountRate,
        Long monthlyCap,
        Long benefitMinSpend,
        List<String> eligibleMerchants
) {
    public static CategoryBenefitResponse from(CardBenefitRule rule) {
        var product = rule.getCardProduct();
        return new CategoryBenefitResponse(
                product.getId(),
                product.getOrganization(),
                product.getProductName(),
                product.getMinSpend(),
                rule.getCategory(),
                rule.getDiscountRate(),
                rule.getMonthlyCap(),
                rule.getMinSpend(),
                rule.getEligibleMerchants()
        );
    }
}
