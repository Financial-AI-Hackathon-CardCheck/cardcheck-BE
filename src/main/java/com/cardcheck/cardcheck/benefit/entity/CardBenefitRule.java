package com.cardcheck.cardcheck.benefit.entity;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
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
import java.util.ArrayList;
import java.util.List;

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

    /**
     * 이 혜택 항목에 적용되는 전월실적 최소금액(원). 카드 전체 minSpend(CardProduct.minSpend, "카드를 쓰기
     * 위한 최소 실적")와 별개로, 카드 하나에 실적 구간별로 다른 혜택이 있는 경우(예: 8만원↑ A혜택 / 20만원↑ B혜택)
     * 이 항목이 실제로 적용되는 구간을 나타낸다. 조건 정보가 없으면 카드 전체 minSpend와 동일하게 0으로 둔다.
     */
    @Column(nullable = false)
    private Long minSpend;

    /**
     * 카테고리 내에서 할인이 적용되는 대상 가맹점명/브랜드명 목록(원문 표기 그대로).
     * 비어있으면 "카테고리 전체에 제한 없이 적용"을 의미한다.
     */
    @ElementCollection
    @CollectionTable(name = "card_benefit_rule_eligible_merchants", joinColumns = @JoinColumn(name = "card_benefit_rule_id"))
    @Column(name = "merchant_name", length = 100)
    private List<String> eligibleMerchants = new ArrayList<>();

    @Builder
    public CardBenefitRule(CardProduct cardProduct, String category, BigDecimal discountRate, Long monthlyCap,
                            Long minSpend, List<String> eligibleMerchants) {
        this.cardProduct = cardProduct;
        this.category = category;
        this.discountRate = discountRate;
        this.monthlyCap = monthlyCap;
        this.minSpend = minSpend != null ? minSpend : 0L;
        this.eligibleMerchants = eligibleMerchants != null ? new ArrayList<>(eligibleMerchants) : new ArrayList<>();
    }
}
