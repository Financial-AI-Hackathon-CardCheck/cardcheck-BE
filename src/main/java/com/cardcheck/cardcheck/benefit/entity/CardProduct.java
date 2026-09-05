package com.cardcheck.cardcheck.benefit.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 카드 상품(카드명 단위). 하나의 카드가 여러 카테고리 혜택 규칙(CardBenefitRule)을 가진다.
 */
@Entity
@Table(name = "card_products")
@EntityListeners(AuditingEntityListener.class)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CardProduct {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** CODEF 카드사 코드. 수동 등록 시 비어있을 수 있어 nullable. */
    @Column(length = 20)
    private String organization;

    @Column(nullable = false, length = 100)
    private String productName;

    /** 전월실적 최소금액(원). 조건 없으면 0. */
    @Column(nullable = false)
    private Long minSpend;

    /** 연회비(원). 정보가 없으면 nullable. */
    @Column
    private Long annualFee;

    @OneToMany(mappedBy = "cardProduct", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<CardBenefitRule> benefitRules = new ArrayList<>();

    @CreatedDate
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @LastModifiedDate
    @Column(nullable = false)
    private LocalDateTime updatedAt;

    @Builder
    public CardProduct(String organization, String productName, Long minSpend, Long annualFee) {
        this.organization = organization;
        this.productName = productName;
        this.minSpend = minSpend != null ? minSpend : 0L;
        this.annualFee = annualFee;
    }

    public void addBenefitRule(String category, BigDecimal discountRate, Long monthlyCap, Long minSpend,
                                List<String> eligibleMerchants) {
        this.benefitRules.add(CardBenefitRule.builder()
                .cardProduct(this)
                .category(category)
                .discountRate(discountRate)
                .monthlyCap(monthlyCap)
                .minSpend(minSpend)
                .eligibleMerchants(eligibleMerchants)
                .build());
    }
}
