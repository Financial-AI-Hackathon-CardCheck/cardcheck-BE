package com.cardcheck.cardcheck.card.dto;

import java.util.List;

public record ConnectCardResponse(
        String connectedId,
        List<CardResponse> cards
) {
}
