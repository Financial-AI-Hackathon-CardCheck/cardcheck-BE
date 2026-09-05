package com.cardcheck.cardcheck.benefit.dto;

import java.util.List;

/**
 * 파싱 결과이자, 사람이 검수/수정 후 저장 확정(confirm)할 때 그대로 다시 보내는 형태.
 */
public record ParsedBenefitResponse(
        String cardName,
        String organization,
        Long minSpend,
        List<BenefitItem> benefits
) {
}
