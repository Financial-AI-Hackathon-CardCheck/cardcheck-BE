package com.cardcheck.cardcheck.card.client.dto;

import java.util.List;

public record CodefCardListResponse(
        CodefResult result,
        List<CodefCardItem> data
) {
}
