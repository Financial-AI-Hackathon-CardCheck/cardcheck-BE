package com.cardcheck.cardcheck.card.client.dto;

/**
 * 승인내역(거래내역) 조회 요청 (POST {host}/v1/kr/card/p/account/approval-list). 날짜는 yyyyMMdd 형식.
 * inquiryType="0"(카드별 조회, default)일 때는 cardNo가 필수.
 * memberStoreInfoType="1"(가맹점 정보 포함)로 요청하면 응답에 가맹점 업종/사업자번호/전화번호/주소가 추가로 내려온다.
 */
public record CodefApprovalListRequest(
        String organization,
        String connectedId,
        String cardNo,
        String startDate,
        String endDate,
        String orderBy,
        String inquiryType,
        String memberStoreInfoType
) {
}
