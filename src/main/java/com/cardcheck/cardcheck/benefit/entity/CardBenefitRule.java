package com.cardcheck.cardcheck.benefit.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * 카드의 카테고리별 혜택 규칙 한 건. category는 Transaction.category / MerchantCategory와 동일한 카테고리 체계를 사용한다.
 */
@Entity
@Table(name = "card_benefit_rules")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CardBenefitRule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "card_product_id", nullable = false)
    private CardProduct cardProduct;

    @Column(nullable = false, length = 30)
    private String category;

    /** 할인율(%). 예: 10.00 = 10% */
    @Column(nullable = false, precision = 5, scale = 2)
    private BigDecimal discountRate;

    /** 월 할인한도(원). 한도 정보가 없으면 nullable. */
    @Column
    private Long monthlyCap;

    @Builder
    public CardBenefitRule(CardProduct cardProduct, String category, BigDecimal discountRate, Long monthlyCap) {
        this.cardProduct = cardProduct;
        this.category = category;
        this.discountRate = discountRate;
        this.monthlyCap = monthlyCap;
    }
}
