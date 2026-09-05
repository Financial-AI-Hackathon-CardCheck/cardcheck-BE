package com.cardcheck.cardcheck.benefit.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * 약관/혜택 원문 텍스트 파싱 요청.
 */
public record BenefitParseRequest(

        @NotBlank(message = "카드명은 필수입니다.")
        String cardName,

        String organization,

        @NotBlank(message = "약관/혜택 원문 텍스트는 필수입니다.")
        String rawText
) {
}
