package com.cardcheck.cardcheck.card.client.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

/** 승인내역 조회 응답의 거래 한 건. */
public record CodefTransactionItem(
        @JsonProperty("resApprovalNo") String approvalNo,
        @JsonProperty("resMemberStoreName") String merchantName,
        @JsonProperty("resUsedDate") String usedDate,
        @JsonProperty("resUsedTime") String usedTime,
        @JsonProperty("resUsedAmount") String usedAmount
) {
}
