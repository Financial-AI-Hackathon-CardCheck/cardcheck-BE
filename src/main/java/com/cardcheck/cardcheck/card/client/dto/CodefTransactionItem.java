package com.cardcheck.cardcheck.card.client.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

/** 승인내역 조회 응답의 거래 한 건. */
public record CodefTransactionItem(
        @JsonProperty("resApprovalNo") String approvalNo,
        @JsonProperty("resMemberStoreName") String merchantName,
        @JsonProperty("resUsedDate") String usedDate,
        @JsonProperty("resUsedTime") String usedTime,
        @JsonProperty("resUsedAmount") String usedAmount,
        /** memberStoreInfoType=1/3 요청 시에만 내려오는 가맹점 업종 (CODEF가 텍스트/코드 중 어떤 형태로 주는지 미확인, 원본 그대로 저장). */
        @JsonProperty("resMemberStoreType") String merchantType
) {
}
