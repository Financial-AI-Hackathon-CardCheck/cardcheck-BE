package com.cardcheck.cardcheck.card.client.dto;

/** 승인내역(거래내역) 조회 요청 (POST {host}/v1/kr/card/p/account/approval-list). 날짜는 yyyyMMdd 형식. */
public record CodefApprovalListRequest(
        String organization,
        String connectedId,
        String startDate,
        String endDate,
        String orderBy
) {
}
