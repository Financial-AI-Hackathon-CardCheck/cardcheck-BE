package com.cardcheck.cardcheck.admin.dto;

import java.util.Map;

public record ReclassifyResultResponse(
        int totalCount,
        Map<String, Long> categoryCounts
) {
}
