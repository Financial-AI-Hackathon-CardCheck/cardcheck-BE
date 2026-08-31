package com.cardcheck.cardcheck.card.dto;

public record SyncResultResponse(
        int syncedCount,
        int totalCount
) {
}
