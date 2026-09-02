package com.cardcheck.cardcheck.benefit.category;

/**
 * 카드사 혜택 설계 기준에 맞춘 가맹점 카테고리.
 * displayName이 실제로 Transaction.category 컬럼에 저장/노출되는 값이다.
 */
public enum MerchantCategory {

    CAFE("카페"),
    CONVENIENCE_STORE("편의점"),
    DELIVERY_APP("배달앱"),
    PUBLIC_TRANSPORT("대중교통"),
    ONLINE_SHOPPING("온라인쇼핑"),
    GAS_STATION("주유"),
    TELECOM("통신비"),
    OTT_SUBSCRIPTION("OTT/구독"),
    UTILITIES("관리비/공과금"),
    CULTURE("영화/문화"),
    HOSPITAL_PHARMACY("병원/약국"),
    DEPARTMENT_STORE("백화점"),
    DINING("외식"),
    MART("마트/슈퍼"),
    CAFETERIA("구내식당"),
    ETC("기타");

    private final String displayName;

    MerchantCategory(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
