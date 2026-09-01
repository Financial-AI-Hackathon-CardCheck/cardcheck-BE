package com.cardcheck.cardcheck.card.client.dto;

/**
 * 승인내역(거래내역) 조회 요청 (POST {host}/v1/kr/card/p/account/approval-list). 날짜는 yyyyMMdd 형식.
 * inquiryType="0"(카드별 조회, default)일 때는 cardNo가 필수.
 */
public record CodefApprovalListRequest(
        String organization,
        String connectedId,
        String cardNo,
        String startDate,
        String endDate,
        String orderBy,
        String inquiryType
) {
}
