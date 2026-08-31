package com.cardcheck.cardcheck.card.client.dto;

import java.util.List;

public record CodefApprovalListResponse(
        CodefResult result,
        List<CodefTransactionItem> data
) {
}
