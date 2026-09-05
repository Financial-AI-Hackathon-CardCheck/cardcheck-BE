package com.cardcheck.cardcheck.benefit.dto;

import com.cardcheck.cardcheck.benefit.entity.CardProduct;

import java.util.List;

public record CardProductResponse(
        Long id,
        String organization,
        String productName,
        Long minSpend,
        Long annualFee,
        List<BenefitItem> benefits
) {
    public static CardProductResponse from(CardProduct product) {
        List<BenefitItem> benefits = product.getBenefitRules().stream()
                .map(rule -> new BenefitItem(rule.getCategory(), rule.getDiscountRate(), rule.getMonthlyCap(), rule.getMinSpend(), rule.getEligibleMerchants()))
                .toList();
        return new CardProductResponse(
                product.getId(),
                product.getOrganization(),
                product.getProductName(),
                product.getMinSpend(),
                product.getAnnualFee(),
                benefits
        );
    }
}
