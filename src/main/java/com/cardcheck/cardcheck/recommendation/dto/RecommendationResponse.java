package com.cardcheck.cardcheck.recommendation.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * GET /recommendations 응답. categoryAllocations/totalMissedAmount/upgradeRecommendation은
 * 전부 규칙 기반 계산 결과이며, aiSummary만 이 계산 결과를 바탕으로 AI가 생성한 자연어 설명이다.
 */
public record RecommendationResponse(
        List<CategoryAllocationDto> categoryAllocations,
        BigDecimal totalMissedAmount,
        UpgradeRecommendationDto upgradeRecommendation,
        NextMilestoneDto nextMilestone,
        List<UrgentExpiringBenefitDto> urgentExpiringBenefits,
        String aiSummary
) {
}
