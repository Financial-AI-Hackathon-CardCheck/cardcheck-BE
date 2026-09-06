package com.cardcheck.cardcheck.card.dto;

import com.cardcheck.cardcheck.card.entity.Card;

public record CardResponse(
        Long id,
        String organization,
        String cardName,
        String cardNo,
        String cardMemberName,
        boolean isActive
) {
    public static CardResponse from(Card card) {
        return new CardResponse(
                card.getId(),
                card.getOrganization(),
                card.getCardName(),
                card.getCardNo(),
                card.getCardMemberName(),
                card.isActive()
        );
    }
}
