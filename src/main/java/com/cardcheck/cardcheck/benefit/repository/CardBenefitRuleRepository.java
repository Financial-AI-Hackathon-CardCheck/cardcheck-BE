package com.cardcheck.cardcheck.benefit.repository;

import com.cardcheck.cardcheck.benefit.entity.CardBenefitRule;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface CardBenefitRuleRepository extends JpaRepository<CardBenefitRule, Long> {

    /** 특정 카테고리 혜택을 가진 규칙을 카드 상품과 함께 조회 (할인율 높은 순). */
    @Query("select r from CardBenefitRule r join fetch r.cardProduct where r.category = :category order by r.discountRate desc")
    List<CardBenefitRule> findByCategoryWithCardProduct(String category);
}
