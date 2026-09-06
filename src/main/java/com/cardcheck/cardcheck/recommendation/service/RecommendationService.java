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
import com.cardcheck.cardcheck.recommendation.dto.ExpiringBenefitDto;
import com.cardcheck.cardcheck.recommendation.dto.MinSpendProgressDto;
import com.cardcheck.cardcheck.recommendation.dto.NextMilestoneDto;
import com.cardcheck.cardcheck.recommendation.dto.RecommendationResponse;
import com.cardcheck.cardcheck.recommendation.dto.UpgradeRecommendationDto;
import com.cardcheck.cardcheck.recommendation.dto.UrgentExpiringBenefitDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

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
    private final CardMatchingService cardMatchingService;

    public RecommendationResponse recommend(Long userId) {
        // 숨긴(isActive=false) 카드는 추천 계산 대상에서 제외한다. sync API는 그대로 두므로
        // 숨긴 동안에도 거래내역은 계속 쌓이고, 다시 보이면 그 데이터가 바로 반영된다.
        List<Card> ownedCards = cardRepository.findAllByUserIdAndIsActiveTrue(userId);
        List<CardProduct> catalog = cardProductRepository.findAllByOrderByIdDesc();

        // 보유 카드 <-> 카탈로그 카드상품 매칭 (매칭 안 되면 혜택 정보 없음으로 계산 제외)
        Map<Long, CardProduct> ownedCardIdToProduct = matchOwnedCardsToProducts(ownedCards, catalog);

        // findRecentTransactions는 사용자 전체 카드 기준으로 조회하므로, 숨긴 카드의 거래는 별도로 걸러낸다.
        List<Transaction> transactions = findRecentTransactions(userId).stream()
                .filter(tx -> tx.getCard().isActive())
                .toList();

        Map<String, CategoryAggregate> aggregatesByCategory = aggregateByCategory(transactions);

        // 혜택 항목별 minSpend(전월실적) 충족 여부를 판단하기 위한 "카드별 실제 이용금액".
        // 보유 카드는 그 Card로 실제 결제한 이번 달 전체 금액(카테고리 무관)을 사용한다.
        Map<Long, BigDecimal> ownedCardTotalSpend = aggregateTotalSpentByCard(transactions);

        List<CategoryAllocationDto> allocations = new ArrayList<>();
        BigDecimal totalMissedAmount = BigDecimal.ZERO;
        UpgradeRecommendationDto upgradeRecommendation = null;
        BigDecimal bestUpgradeDiff = BigDecimal.ZERO;

        // 규칙(rule) 단위로 "대상 가맹점 매칭" AI 호출 결과를 캐싱해, 같은 규칙이 보유/카탈로그 탐색에서
        // 중복 평가돼도 호출이 한 번만 나가도록 한다.
        Map<Long, Set<String>> matchedMerchantsCache = new HashMap<>();

        for (CategoryAggregate aggregate : aggregatesByCategory.values()) {
            String category = aggregate.category();
            BigDecimal totalSpent = aggregate.totalSpent();

            BestBenefit bestOwned = findBestBenefitOwned(ownedCards, ownedCardIdToProduct, ownedCardTotalSpend,
                    category, aggregate, matchedMerchantsCache);
            BestBenefit catalogBest = findBestBenefitCatalog(catalog, category, aggregate, matchedMerchantsCache);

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

            // bestOwnedCard가 없으면(혜택 매칭 자체가 안 된 경우) 실적 문제가 아니므로 null.
            // bestOwnedCard가 있으면 그 카드로 실제 적용된 혜택 규칙의 minSpend와, 그 카드의 이번 달 전체 결제 총액을 비교한다.
            MinSpendProgressDto minSpendProgress = buildMinSpendProgress(bestOwned);
            ExpiringBenefitDto expiringBenefit = buildExpiringBenefit(bestOwned, ownedDiscount, minSpendProgress);

            allocations.add(new CategoryAllocationDto(
                    category,
                    totalSpent,
                    aggregate.count(),
                    bestOwned != null ? bestOwned.cardName() : null,
                    ownedDiscount,
                    minSpendProgress,
                    expiringBenefit,
                    betterCard
            ));
        }

        allocations.sort(Comparator.comparing(CategoryAllocationDto::totalSpent).reversed());

        NextMilestoneDto nextMilestone = findNextMilestone(allocations);
        List<UrgentExpiringBenefitDto> urgentExpiringBenefits = findUrgentExpiringBenefits(allocations);
        String aiSummary = generateAiSummary(allocations, totalMissedAmount, upgradeRecommendation);

        return new RecommendationResponse(allocations, totalMissedAmount, upgradeRecommendation, nextMilestone,
                urgentExpiringBenefits, aiSummary);
    }

    /**
     * bestOwned가 null(보유 카드 중 혜택 매칭 자체가 안 됨)이면 실적 문제가 아니라 애초에 혜택이 없는 케이스이므로 null.
     * bestOwned가 있으면 그 카드에 적용된 혜택 규칙의 minSpend와 그 카드의 이번 달 전체 결제 총액을 비교해 진행 상황을 채운다.
     */
    private MinSpendProgressDto buildMinSpendProgress(BestBenefit bestOwned) {
        if (bestOwned == null) {
            return null;
        }
        BigDecimal current = bestOwned.cardTotalSpent();
        BigDecimal required = BigDecimal.valueOf(bestOwned.minSpend());
        BigDecimal remaining = required.subtract(current);
        if (remaining.compareTo(BigDecimal.ZERO) < 0) {
            remaining = BigDecimal.ZERO;
        }
        boolean achieved = current.compareTo(required) >= 0;
        return new MinSpendProgressDto(bestOwned.minSpend(), current, remaining, achieved);
    }

    /**
     * 월 한도(monthlyCap)가 있는 혜택 중, 이번 달이 끝나기 전에 다 못 채우면 사라지는 남은 한도를 안내한다.
     * 조건: bestOwned가 있고, 실적 조건이 없거나(minSpendProgress==null) 이미 충족했고(achieved),
     * monthlyCap이 있으며, 아직 한도를 다 채우지 못한 경우(expectedDiscount < monthlyCap)만 대상이다.
     * 실적 미달이면 할인이 어차피 0원이라 소멸 알림이 의미가 없으므로 제외한다.
     */
    private ExpiringBenefitDto buildExpiringBenefit(BestBenefit bestOwned, BigDecimal ownedDiscount,
                                                      MinSpendProgressDto minSpendProgress) {
        if (bestOwned == null) {
            return null;
        }
        if (minSpendProgress != null && !minSpendProgress.achieved()) {
            return null;
        }
        Long monthlyCap = bestOwned.monthlyCap();
        if (monthlyCap == null) {
            return null;
        }
        if (ownedDiscount.compareTo(BigDecimal.valueOf(monthlyCap)) >= 0) {
            return null; // 이미 한도를 다 채움 -> 소멸될 게 없음
        }
        BigDecimal remaining = BigDecimal.valueOf(monthlyCap).subtract(ownedDiscount);
        return new ExpiringBenefitDto(bestOwned.cardName(), monthlyCap, ownedDiscount, remaining, daysLeftInMonth());
    }

    /** 오늘(포함)부터 이번 달 마지막 날까지 남은 일수. 서버 시스템 날짜(LocalDate.now()) 기준. */
    private int daysLeftInMonth() {
        LocalDate today = LocalDate.now();
        LocalDate lastDayOfMonth = today.withDayOfMonth(today.lengthOfMonth());
        return (int) ChronoUnit.DAYS.between(today, lastDayOfMonth) + 1;
    }

    /**
     * expiringBenefit이 있는 카테고리 중 daysLeftInMonth가 7일 이하로 임박한 것들만 remaining 내림차순으로 정렬해 제공한다.
     */
    private List<UrgentExpiringBenefitDto> findUrgentExpiringBenefits(List<CategoryAllocationDto> allocations) {
        return allocations.stream()
                .filter(allocation -> allocation.expiringBenefit() != null)
                .filter(allocation -> allocation.expiringBenefit().daysLeftInMonth() <= 7)
                .map(allocation -> new UrgentExpiringBenefitDto(
                        allocation.category(),
                        allocation.expiringBenefit().cardName(),
                        allocation.expiringBenefit().remaining(),
                        allocation.expiringBenefit().daysLeftInMonth()))
                .sorted(Comparator.comparing(UrgentExpiringBenefitDto::remaining).reversed())
                .toList();
    }

    /**
     * minSpendProgress.achieved가 false인 카테고리들 중 remaining이 가장 작은(=실적 채우기까지 가장 가까운)
     * 카테고리 하나를 안내한다. 해당하는 카테고리가 없으면 null.
     */
    private NextMilestoneDto findNextMilestone(List<CategoryAllocationDto> allocations) {
        CategoryAllocationDto closest = null;
        for (CategoryAllocationDto allocation : allocations) {
            MinSpendProgressDto progress = allocation.minSpendProgress();
            if (progress == null || progress.achieved()) {
                continue;
            }
            if (closest == null || progress.remaining().compareTo(closest.minSpendProgress().remaining()) < 0) {
                closest = allocation;
            }
        }
        if (closest == null) {
            return null;
        }
        return new NextMilestoneDto(closest.category(), closest.bestOwnedCard(), closest.minSpendProgress().remaining());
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

    /** 카드별 전체(전 카테고리 합산) 이용금액. minSpend 조건 충족 여부 판단에 쓰인다. */
    private Map<Long, BigDecimal> aggregateTotalSpentByCard(List<Transaction> transactions) {
        Map<Long, BigDecimal> result = new HashMap<>();
        for (Transaction tx : transactions) {
            Long cardId = tx.getCard().getId();
            result.merge(cardId, tx.getAmount(), BigDecimal::add);
        }
        return result;
    }

    private Map<String, CategoryAggregate> aggregateByCategory(List<Transaction> transactions) {
        Map<String, CategoryAggregate> result = new HashMap<>();
        for (Transaction tx : transactions) {
            String category = tx.getCategory();
            if (category == null || category.isBlank()) {
                continue; // 미분류 거래는 집계에서 제외
            }
            List<Transaction> txs = new ArrayList<>();
            txs.add(tx);
            result.merge(category, new CategoryAggregate(category, tx.getAmount(), 1, txs), CategoryAggregate::merge);
        }
        return result;
    }

    /** Card.cardName과 CardProduct.productName을 매칭한다(표기 차이 대응은 CardMatchingService 참고). */
    private Map<Long, CardProduct> matchOwnedCardsToProducts(List<Card> ownedCards, List<CardProduct> catalog) {
        Map<Long, CardProduct> matched = new HashMap<>();
        for (Card card : ownedCards) {
            cardMatchingService.findMatchingProduct(card.getCardName(), catalog)
                    .ifPresent(product -> matched.put(card.getId(), product));
        }
        return matched;
    }

    /** 보유 카드 중, 매칭된 혜택 정보로 특정 카테고리에서 가장 유리한 카드를 찾는다. */
    private BestBenefit findBestBenefitOwned(List<Card> ownedCards, Map<Long, CardProduct> ownedCardIdToProduct,
                                              Map<Long, BigDecimal> ownedCardTotalSpend, String category,
                                              CategoryAggregate aggregate, Map<Long, Set<String>> matchedMerchantsCache) {
        BestBenefit best = null;
        for (Card card : ownedCards) {
            CardProduct product = ownedCardIdToProduct.get(card.getId());
            if (product == null) {
                continue; // 혜택 정보 없음 -> 계산에서 제외
            }
            BigDecimal cardTotalSpent = ownedCardTotalSpend.getOrDefault(card.getId(), BigDecimal.ZERO);
            BestBenefit candidate = benefitFor(product, category, aggregate, card.getCardName(), cardTotalSpent, matchedMerchantsCache);
            if (candidate != null && (best == null || candidate.discount().compareTo(best.discount()) > 0)) {
                best = candidate;
            }
        }
        return best;
    }

    /**
     * 카탈로그 전체 카드상품(업그레이드 추천 후보) 중 특정 카테고리 최고 혜택 카드를 찾는다.
     * 설계 의도: 미보유 카드는 실제로 결제해본 적이 없으므로 전월실적(cardTotalSpent)을 0원으로 간주한다.
     * 그 결과 benefitFor()의 minSpend 필터에 의해 minSpend > 0인 혜택 규칙은 전부 후보에서 제외되고,
     * minSpend = 0(실적 조건 없음)인 혜택만 "확실히 받을 수 있는 혜택"으로 남는다.
     * 사용자의 전체 소비액 등으로 실적을 채울 것이라고 낙관적으로 가정하지 않고, 실제로 써봐야 아는 것이므로
     * 보수적으로(실적 조건이 있는 혜택은 추천에 포함하지 않는 방향으로) 계산한다.
     */
    private BestBenefit findBestBenefitCatalog(List<CardProduct> catalog, String category,
                                                CategoryAggregate aggregate, Map<Long, Set<String>> matchedMerchantsCache) {
        BestBenefit best = null;
        for (CardProduct product : catalog) {
            BestBenefit candidate = benefitFor(product, category, aggregate, product.getProductName(), BigDecimal.ZERO, matchedMerchantsCache);
            if (candidate != null && (best == null || candidate.discount().compareTo(best.discount()) > 0)) {
                best = candidate;
            }
        }
        return best;
    }

    /**
     * 같은 category 값을 가진 혜택 규칙이 여러 개 있을 수 있다(할인율/한도/실적조건/대상가맹점이 다른 별도 항목).
     *
     * "실적 조건 충족 여부"와 "할인액 계산"은 서로 다른 금액 기준을 쓴다는 점이 중요하다.
     * - 실적 충족 여부: cardTotalSpent, 즉 그 카드로 실제 결제한 이번 달 전체 금액(카테고리 무관)과
     *   각 규칙의 minSpend를 비교한다. category별 지출 총액(aggregate.totalSpent())은 여기 쓰지 않는다.
     * - 할인액 계산: aggregate(해당 카테고리 지출) 기준으로, eligibleMerchants가 있으면 그중 매칭된
     *   가맹점 지출만 사용한다(resolveEligibleSpent).
     * cardTotalSpent로 minSpend를 충족하는 규칙만 후보로 삼고, 후보 중 실제 할인액이 가장 큰 규칙을 적용한다.
     */
    private BestBenefit benefitFor(CardProduct product, String category, CategoryAggregate aggregate,
                                    String displayName, BigDecimal cardTotalSpent,
                                    Map<Long, Set<String>> matchedMerchantsCache) {
        BestBenefit best = null;
        for (CardBenefitRule rule : product.getBenefitRules()) {
            if (!rule.getCategory().equals(category)) {
                continue;
            }
            if (cardTotalSpent.compareTo(BigDecimal.valueOf(rule.getMinSpend())) < 0) {
                continue; // 이 혜택 항목의 전월실적 조건을 충족하지 못함 -> 후보에서 제외
            }
            BigDecimal eligibleSpent = resolveEligibleSpent(rule, aggregate, matchedMerchantsCache);
            BigDecimal discount = calculateDiscount(eligibleSpent, rule.getDiscountRate(), rule.getMonthlyCap());
            if (best == null || discount.compareTo(best.discount()) > 0) {
                best = new BestBenefit(displayName, discount, rule.getMinSpend(), cardTotalSpent, rule.getMonthlyCap());
            }
        }
        return best;
    }

    /**
     * 규칙에 대상 가맹점 제한(eligibleMerchants)이 없으면 카테고리 전체 지출액을 그대로 쓴다.
     * 제한이 있으면 그 카테고리의 실제 거래 가맹점명들 중 대상 가맹점에 해당하는 것만 AI로 판별해
     * 그 금액만 할인 계산에 사용한다. 같은 규칙에 대한 판별 결과는 캐시해서 한 번만 호출한다.
     */
    private BigDecimal resolveEligibleSpent(CardBenefitRule rule, CategoryAggregate aggregate,
                                             Map<Long, Set<String>> matchedMerchantsCache) {
        List<String> eligibleMerchants = rule.getEligibleMerchants();
        if (eligibleMerchants == null || eligibleMerchants.isEmpty()) {
            return aggregate.totalSpent();
        }

        Set<String> matched = matchedMerchantsCache.computeIfAbsent(rule.getId(),
                id -> matchEligibleMerchants(aggregate, eligibleMerchants));

        BigDecimal eligibleSpent = BigDecimal.ZERO;
        for (Transaction tx : aggregate.transactions()) {
            if (matched.contains(tx.getMerchantName())) {
                eligibleSpent = eligibleSpent.add(tx.getAmount());
            }
        }
        return eligibleSpent;
    }

    /**
     * 카테고리 내 실제 거래 가맹점명 목록 중, 혜택 규칙의 대상 가맹점(eligibleMerchants)에 해당하는 것만
     * Gemini에게 한 번의 호출로 판별시킨다. 실패 시 혜택을 부풀리지 않기 위해 보수적으로 빈 집합(할인 0원)을 반환한다.
     */
    private Set<String> matchEligibleMerchants(CategoryAggregate aggregate, List<String> eligibleMerchants) {
        Set<String> uniqueMerchants = new HashSet<>();
        for (Transaction tx : aggregate.transactions()) {
            uniqueMerchants.add(tx.getMerchantName());
        }

        try {
            String systemPrompt = """
                    당신은 카드 거래 가맹점명이 특정 카드 혜택의 대상 가맹점 목록에 해당하는지 판별하는 도우미입니다.
                    사용자 메시지에 "대상 가맹점 목록"과 "거래 가맹점명 목록"이 주어집니다.
                    거래 가맹점명 목록 중, 대상 가맹점 목록에 해당하는(같은 브랜드/상호로 볼 수 있는) 가맹점명만 골라
                    JSON 배열로 응답하세요. 대상 가맹점 목록에 없는 가맹점명은 절대 포함하지 마세요.
                    애매하면 포함하지 말고 제외하세요(보수적으로 판단).
                    반드시 아래 JSON 배열 형식으로만 응답하세요. 입력에 없던 가맹점명을 새로 만들어내지 마세요.
                    JSON 외의 설명, 코드블록 마크다운(```), 주석을 절대 포함하지 마세요.

                    출력 형식: ["가맹점명1", "가맹점명2"]
                    """;
            String userPrompt = """
                    대상 가맹점 목록: %s
                    거래 가맹점명 목록: %s
                    """.formatted(eligibleMerchants, uniqueMerchants);

            String rawResponse = geminiClient.complete(systemPrompt, userPrompt);
            return parseMatchedMerchants(rawResponse, uniqueMerchants);
        } catch (BenefitParsingException e) {
            log.error("대상 가맹점 매칭 AI 호출 실패, 해당 카테고리는 할인 0원으로 보수적 처리합니다. eligibleMerchants={}",
                    eligibleMerchants, e);
            return Set.of();
        } catch (RuntimeException e) {
            log.error("대상 가맹점 매칭 중 예상치 못한 오류, 해당 카테고리는 할인 0원으로 보수적 처리합니다. eligibleMerchants={}",
                    eligibleMerchants, e);
            return Set.of();
        }
    }

    private Set<String> parseMatchedMerchants(String rawResponse, Set<String> uniqueMerchants) {
        int start = rawResponse.indexOf('[');
        int end = rawResponse.lastIndexOf(']');
        if (start < 0 || end < 0 || end < start) {
            log.error("대상 가맹점 매칭 응답에서 JSON 배열을 찾을 수 없음, 할인 0원으로 처리: {}", rawResponse);
            return Set.of();
        }
        String json = rawResponse.substring(start, end + 1);

        try {
            var root = objectMapper.readTree(json);
            if (!root.isArray()) {
                return Set.of();
            }
            Set<String> matched = new HashSet<>();
            for (var node : root) {
                String value = node.asString(null);
                // AI가 만들어낸 값이 아니라 실제 거래 가맹점명 목록에 있는 것만 신뢰한다.
                if (value != null && uniqueMerchants.contains(value)) {
                    matched.add(value);
                }
            }
            return matched;
        } catch (Exception e) {
            log.error("대상 가맹점 매칭 응답 파싱 실패, 할인 0원으로 처리: {}", rawResponse, e);
            return Set.of();
        }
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

                    출력 형식 지침(반드시 지킬 것):
                    - 응답은 오직 순수한 한국어 문장이어야 합니다.
                    - {"message": ...}, {"summary": ...} 같은 JSON 객체나 배열로 감싸지 마세요.
                    - 따옴표, 코드블록 마크다운(```), 중괄호, 키-값 형식을 절대 사용하지 마세요.
                    - 첫 글자부터 마지막 글자까지 순수한 설명 문장 그 자체만 출력하세요.
                    """;
            String userPrompt = "계산 결과: " + objectMapper.writeValueAsString(buildSummaryPayload(allocations, totalMissedAmount, upgradeRecommendation));

            String rawSummary = geminiClient.completePlainText(systemPrompt, userPrompt);
            return extractPlainSummary(rawSummary);
        } catch (BenefitParsingException e) {
            log.warn("추천 결과 AI 요약 생성 실패, 기본 문구로 대체합니다.", e);
            return defaultSummary(totalMissedAmount);
        } catch (RuntimeException e) {
            log.warn("추천 결과 AI 요약 생성 중 예상치 못한 오류, 기본 문구로 대체합니다.", e);
            return defaultSummary(totalMissedAmount);
        }
    }

    /**
     * completePlainText로 순수 문장을 요청했지만, 모델이 그래도 {"message": "..."} / {"summary": "..."}
     * 형태의 JSON으로 감싸서 응답하는 경우에 대비한 방어 로직. JSON이면 message/summary 값만 뽑아내고,
     * JSON이 아니면(의도한 대로 순수 문장이면) 그대로 반환한다.
     */
    private String extractPlainSummary(String rawSummary) {
        String trimmed = rawSummary.trim();
        if (!trimmed.startsWith("{")) {
            return trimmed;
        }
        try {
            var root = objectMapper.readTree(trimmed);
            var messageNode = root.get("message");
            if (messageNode == null) {
                messageNode = root.get("summary");
            }
            if (messageNode != null && !messageNode.isNull()) {
                return messageNode.asString().trim();
            }
        } catch (Exception e) {
            log.warn("AI 요약 응답이 JSON 형태로 보였으나 파싱 실패, 원문 그대로 사용합니다: {}", trimmed, e);
        }
        return trimmed;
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

    private record CategoryAggregate(String category, BigDecimal totalSpent, int count, List<Transaction> transactions) {
        private CategoryAggregate merge(CategoryAggregate other) {
            List<Transaction> merged = new ArrayList<>(transactions);
            merged.addAll(other.transactions);
            return new CategoryAggregate(category, totalSpent.add(other.totalSpent), count + other.count, merged);
        }
    }

    /**
     * minSpend/cardTotalSpent/monthlyCap은 minSpendProgress, expiringBenefit 응답 구성을 위해 함께
     * 들고 다닌다(할인 계산 자체에는 영향 없음).
     */
    private record BestBenefit(String cardName, BigDecimal discount, Long minSpend, BigDecimal cardTotalSpent,
                                Long monthlyCap) {
    }
}
