package com.cardcheck.cardcheck.benefit.service;

import com.cardcheck.cardcheck.benefit.dto.BenefitConfirmRequest;
import com.cardcheck.cardcheck.benefit.dto.BenefitItem;
import com.cardcheck.cardcheck.benefit.dto.CardProductResponse;
import com.cardcheck.cardcheck.benefit.dto.CategoryBenefitResponse;
import com.cardcheck.cardcheck.benefit.entity.CardProduct;
import com.cardcheck.cardcheck.benefit.repository.CardBenefitRuleRepository;
import com.cardcheck.cardcheck.benefit.repository.CardProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BenefitService {

    private final CardProductRepository cardProductRepository;
    private final CardBenefitRuleRepository cardBenefitRuleRepository;

    /** 사람이 검수한 최종본을 CardProduct + CardBenefitRule로 저장한다. */
    @Transactional
    public CardProductResponse confirm(BenefitConfirmRequest request) {
        CardProduct product = CardProduct.builder()
                .organization(request.organization())
                .productName(request.cardName())
                .minSpend(request.minSpend())
                .build();

        for (BenefitItem benefit : request.benefits()) {
            product.addBenefitRule(benefit.category(), benefit.discountRate(), benefit.monthlyCap(), benefit.minSpend(), benefit.eligibleMerchants());
        }

        CardProduct saved = cardProductRepository.save(product);
        return CardProductResponse.from(saved);
    }

    public List<CardProductResponse> getAll() {
        return cardProductRepository.findAllByOrderByIdDesc().stream()
                .map(CardProductResponse::from)
                .toList();
    }

    public List<CategoryBenefitResponse> getByCategory(String category) {
        return cardBenefitRuleRepository.findByCategoryWithCardProduct(category).stream()
                .map(CategoryBenefitResponse::from)
                .toList();
    }
}
