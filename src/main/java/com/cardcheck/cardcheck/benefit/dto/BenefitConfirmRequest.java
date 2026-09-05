package com.cardcheck.cardcheck.benefit.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * 사람이 검수/수정한 최종본. parse 응답과 동일한 형태를 유효성 검증만 추가해서 받는다.
 */
public record BenefitConfirmRequest(

        @NotBlank(message = "카드명은 필수입니다.")
        String cardName,

        String organization,

        Long minSpend,

        @Valid
        @NotNull(message = "혜택 목록은 필수입니다.")
        List<BenefitItem> benefits
) {
}
