package com.cardcheck.cardcheck.recommendation.service;

import com.cardcheck.cardcheck.benefit.client.GeminiClient;
import com.cardcheck.cardcheck.benefit.entity.CardBenefitRule;
import com.cardcheck.cardcheck.benefit.entity.CardProduct;
import com.cardcheck.cardcheck.benefit.exception.BenefitParsingException;
import com.cardcheck.cardcheck.benefit.repository.CardProductRepository;
import com.cardcheck.cardcheck.card.entity.Card;
import com.cardcheck.cardcheck.card.entity.Transaction;
import com.cardcheck.cardcheck.card.repository.CardRepository;
import com.cardcheck.cardcheck.card.repository.TransactionRepository;
import com.cardcheck.cardcheck.recommendation.dto.BetterCardDto;
import com.cardcheck.cardcheck.recommendation.dto.CategoryAllocationDto;
import com.cardcheck.cardcheck.recommendation.dto.RecommendationResponse;
import com.cardcheck.cardcheck.recommendation.dto.UpgradeRecommendationDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 사용자 소비 분석 기반 카드 혜택 최적 분배 + 업그레이드 추천.
 * 계산(categoryAllocations/totalMissedAmount/upgradeRecommendation)은 전부 규칙 기반이며
 * AI는 aiSummary(자연어 설명) 생성에만 쓰인다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class RecommendationService {

    /** 카테고리별 "유의미한" 업그레이드 기준 금액(월, 원). */
    private static final BigDecimal SIGNIFICANT_DIFF_THRESHOLD = BigDecimal.valueOf(1000);

    private final CardRepository cardRepository;
    private final TransactionRepository transactionRepository;
    private final CardProductRepository cardProductRepository;
    private final GeminiClient geminiClient;
    private final ObjectMapper objectMapper;

    public RecommendationResponse recommend(Long userId) {
        List<Card> ownedCards = cardRepository.findAllByUserId(userId);
        List<CardProduct> catalog = cardProductRepository.findAllByOrderByIdDesc();

        // 보유 카드 <-> 카탈로그 카드상품 매칭 (매칭 안 되면 혜택 정보 없음으로 계산 제외)
        Map<Long, CardProduct> ownedCardIdToProduct = matchOwnedCardsToProducts(ownedCards, catalog);

        List<Transaction> transactions = findRecentTransactions(userId);

        Map<String, CategoryAggregate> aggregatesByCategory = aggregateByCategory(transactions);

        List<CategoryAllocationDto> allocations = new ArrayList<>();
        BigDecimal totalMissedAmount = BigDecimal.ZERO;
        UpgradeRecommendationDto upgradeRecommendation = null;
        BigDecimal bestUpgradeDiff = BigDecimal.ZERO;

        for (CategoryAggregate aggregate : aggregatesByCategory.values()) {
            String category = aggregate.category();
            BigDecimal totalSpent = aggregate.totalSpent();

            BestBenefit bestOwned = findBestBenefit(ownedCards, ownedCardIdToProduct, category, totalSpent);
            BestBenefit catalogBest = findBestBenefit(catalog, category, totalSpent);

            BigDecimal ownedDiscount = bestOwned != null ? bestOwned.discount() : BigDecimal.ZERO;
            BigDecimal catalogDiscount = catalogBest != null ? catalogBest.discount() : BigDecimal.ZERO;
            BigDecimal diff = catalogDiscount.subtract(ownedDiscount);
            if (diff.compareTo(BigDecimal.ZERO) < 0) {
                diff = BigDecimal.ZERO;
            }

            BetterCardDto betterCard = null;
            boolean isDifferentCard = catalogBest != null
                    && (bestOwned == null || !catalogBest.cardName().equals(bestOwned.cardName()));
            if (isDifferentCard && diff.compareTo(SIGNIFICANT_DIFF_THRESHOLD) >= 0) {
                betterCard = new BetterCardDto(catalogBest.cardName(), catalogDiscount);
                if (diff.compareTo(bestUpgradeDiff) > 0) {
                    bestUpgradeDiff = diff;
                    upgradeRecommendation = new UpgradeRecommendationDto(catalogBest.cardName(), category, diff);
                }
            }

            totalMissedAmount = totalMissedAmount.add(diff);

            allocations.add(new CategoryAllocationDto(
                    category,
                    totalSpent,
                    aggregate.count(),
                    bestOwned != null ? bestOwned.cardName() : null,
                    ownedDiscount,
                    betterCard
            ));
        }

        allocations.sort(Comparator.comparing(CategoryAllocationDto::totalSpent).reversed());

        String aiSummary = generateAiSummary(allocations, totalMissedAmount, upgradeRecommendation);

        return new RecommendationResponse(allocations, totalMissedAmount, upgradeRecommendation, aiSummary);
    }

    private List<Transaction> findRecentTransactions(Long userId) {
        LocalDateTime oneMonthAgo = LocalDateTime.now().minusMonths(1);
        List<Transaction> recent = transactionRepository.findAllByCard_UserIdAndApprovedAtAfter(userId, oneMonthAgo);
        if (!recent.isEmpty()) {
            return recent;
        }
        // 최근 1개월 데이터가 없으면(테스트/초기 사용자) 전체 기간으로 폴백
        return transactionRepository.findAllByCard_UserId(userId);
    }

    private Map<String, CategoryAggregate> aggregateByCategory(List<Transaction> transactions) {
        Map<String, CategoryAggregate> result = new HashMap<>();
        for (Transaction tx : transactions) {
            String category = tx.getCategory();
            if (category == null || category.isBlank()) {
                continue; // 미분류 거래는 집계에서 제외
            }
            result.merge(category, new CategoryAggregate(category, tx.getAmount(), 1), CategoryAggregate::merge);
        }
        return result;
    }

    /** Card.cardName과 CardProduct.productName을 느슨하게(대소문자/공백 무시, 부분포함) 매칭한다. */
    private Map<Long, CardProduct> matchOwnedCardsToProducts(List<Card> ownedCards, List<CardProduct> catalog) {
        Map<Long, CardProduct> matched = new HashMap<>();
        for (Card card : ownedCards) {
            findMatchingProduct(card.getCardName(), catalog).ifPresent(product -> matched.put(card.getId(), product));
        }
        return matched;
    }

    private Optional<CardProduct> findMatchingProduct(String cardName, List<CardProduct> catalog) {
        if (cardName == null || cardName.isBlank()) {
            return Optional.empty();
        }
        // 1차: 정확히 일치(대소문자 무시)
        for (CardProduct product : catalog) {
            if (cardName.trim().equalsIgnoreCase(product.getProductName().trim())) {
                return Optional.of(product);
            }
        }
        // 2차: 공백 제거 후 서로 포함 관계(느슨한 매칭)
        String normalizedCardName = normalize(cardName);
        for (CardProduct product : catalog) {
            String normalizedProductName = normalize(product.getProductName());
            if (normalizedCardName.contains(normalizedProductName) || normalizedProductName.contains(normalizedCardName)) {
                return Optional.of(product);
            }
        }
        return Optional.empty();
    }

    private String normalize(String value) {
        return value.trim().toLowerCase().replaceAll("\\s+", "");
    }

    /** 보유 카드 중, 매칭된 혜택 정보로 특정 카테고리에서 가장 유리한 카드를 찾는다. */
    private BestBenefit findBestBenefit(List<Card> ownedCards, Map<Long, CardProduct> ownedCardIdToProduct,
                                         String category, BigDecimal totalSpent) {
        BestBenefit best = null;
        for (Card card : ownedCards) {
            CardProduct product = ownedCardIdToProduct.get(card.getId());
            if (product == null) {
                continue; // 혜택 정보 없음 -> 계산에서 제외
            }
            BestBenefit candidate = benefitFor(product, category, totalSpent, card.getCardName());
            if (candidate != null && (best == null || candidate.discount().compareTo(best.discount()) > 0)) {
                best = candidate;
            }
        }
        return best;
    }

    /** 카탈로그 전체 카드상품 중 특정 카테고리 최고 혜택 카드를 찾는다. */
    private BestBenefit findBestBenefit(List<CardProduct> catalog, String category, BigDecimal totalSpent) {
        BestBenefit best = null;
        for (CardProduct product : catalog) {
            BestBenefit candidate = benefitFor(product, category, totalSpent, product.getProductName());
            if (candidate != null && (best == null || candidate.discount().compareTo(best.discount()) > 0)) {
                best = candidate;
            }
        }
        return best;
    }

    private BestBenefit benefitFor(CardProduct product, String category, BigDecimal totalSpent, String displayName) {
        for (CardBenefitRule rule : product.getBenefitRules()) {
            if (rule.getCategory().equals(category)) {
                BigDecimal discount = calculateDiscount(totalSpent, rule.getDiscountRate(), rule.getMonthlyCap());
                return new BestBenefit(displayName, discount);
            }
        }
        return null;
    }

    private BigDecimal calculateDiscount(BigDecimal spent, BigDecimal discountRate, Long monthlyCap) {
        BigDecimal discount = spent.multiply(discountRate)
                .divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP);
        if (monthlyCap != null) {
            discount = discount.min(BigDecimal.valueOf(monthlyCap));
        }
        return discount;
    }

    /**
     * 계산 결과를 GeminiClient로 자연어 설명을 생성한다. 실패해도 계산 결과 자체는 이미 반환 대상에 포함되어 있으므로,
     * 여기서는 실패를 삼키고 기본 문구로 대체한다(전체 API가 막히지 않도록).
     */
    private String generateAiSummary(List<CategoryAllocationDto> allocations, BigDecimal totalMissedAmount,
                                      UpgradeRecommendationDto upgradeRecommendation) {
        try {
            String systemPrompt = """
                    당신은 카드 소비 분석 결과를 사용자에게 설명하는 도우미입니다.
                    아래 사용자 메시지에 포함된 JSON은 이미 계산이 끝난 결과입니다.
                    이 JSON에 있는 금액, 카테고리명, 카드명을 절대 임의로 바꾸거나 새로 만들어내지 말고
                    있는 그대로 인용해서 2~3문장의 친근한 한국어 설명으로 요약하세요.
                    JSON에 없는 카테고리, 카드명, 금액은 절대 언급하지 마세요.
                    설명 문장 외의 다른 텍스트(따옴표, 마크다운, JSON 등)는 출력하지 마세요.
                    """;
            String userPrompt = "계산 결과: " + objectMapper.writeValueAsString(buildSummaryPayload(allocations, totalMissedAmount, upgradeRecommendation));

            return geminiClient.complete(systemPrompt, userPrompt);
        } catch (BenefitParsingException e) {
            log.warn("추천 결과 AI 요약 생성 실패, 기본 문구로 대체합니다.", e);
            return defaultSummary(totalMissedAmount);
        } catch (RuntimeException e) {
            log.warn("추천 결과 AI 요약 생성 중 예상치 못한 오류, 기본 문구로 대체합니다.", e);
            return defaultSummary(totalMissedAmount);
        }
    }

    private String defaultSummary(BigDecimal totalMissedAmount) {
        return "이번 분석 결과, 보유 카드로 놓친 혜택 추정액은 약 %s원입니다. 자세한 내용은 카테고리별 결과를 확인해주세요."
                .formatted(totalMissedAmount.toPlainString());
    }

    /** 프롬프트에 그대로 인용시킬 요약 JSON(전체 응답을 다 넣지 않고 핵심 숫자만 압축). */
    private ObjectNode buildSummaryPayload(List<CategoryAllocationDto> allocations, BigDecimal totalMissedAmount,
                                            UpgradeRecommendationDto upgradeRecommendation) {
        ObjectNode root = objectMapper.createObjectNode();
        root.put("totalMissedAmount", totalMissedAmount);

        ArrayNode categories = root.putArray("categories");
        for (CategoryAllocationDto allocation : allocations) {
            ObjectNode node = categories.addObject();
            node.put("category", allocation.category());
            node.put("totalSpent", allocation.totalSpent());
            node.put("bestOwnedCard", allocation.bestOwnedCard());
            node.put("expectedDiscount", allocation.expectedDiscount());
            if (allocation.betterCardAvailable() != null) {
                node.put("betterCardName", allocation.betterCardAvailable().cardName());
                node.put("betterCardDiscount", allocation.betterCardAvailable().expectedDiscount());
            }
        }

        if (upgradeRecommendation != null) {
            ObjectNode upgrade = root.putObject("upgradeRecommendation");
            upgrade.put("cardName", upgradeRecommendation.cardName());
            upgrade.put("category", upgradeRecommendation.category());
            upgrade.put("additionalDiscount", upgradeRecommendation.additionalDiscount());
        }

        return root;
    }

    private record CategoryAggregate(String category, BigDecimal totalSpent, int count) {
        private CategoryAggregate merge(CategoryAggregate other) {
            return new CategoryAggregate(category, totalSpent.add(other.totalSpent), count + other.count);
        }
    }

    private record BestBenefit(String cardName, BigDecimal discount) {
    }
}
