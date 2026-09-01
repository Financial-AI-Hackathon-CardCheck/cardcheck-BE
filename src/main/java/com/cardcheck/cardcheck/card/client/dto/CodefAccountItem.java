package com.cardcheck.cardcheck.card.client.dto;

/**
 * 계정 등록 요청의 accountList 배열 안에 들어가는 계정 항목 하나.
 * CODEF 공식 스펙 기준: countryCode="KR", businessType="CD"(카드), clientType="P"(개인)로 고정.
 */
public record CodefAccountItem(
        String countryCode,
        String businessType,
        String organization,
        String clientType,
        String loginType,
        String id,
        String password
) {
    private static final String COUNTRY_CODE_KR = "KR";
    private static final String BUSINESS_TYPE_CARD = "CD";
    private static final String CLIENT_TYPE_PERSONAL = "P";

    public static CodefAccountItem ofPersonalCard(String organization, String loginType, String id, String password) {
        return new CodefAccountItem(COUNTRY_CODE_KR, BUSINESS_TYPE_CARD, organization, CLIENT_TYPE_PERSONAL, loginType, id, password);
    }
}
