package com.cardcheck.cardcheck.card.client.dto;

public record CodefAccountCreateResponse(
        CodefResult result,
        CodefAccountCreateData data
) {

    public record CodefAccountCreateData(
            String connectedId
    ) {
    }
}
