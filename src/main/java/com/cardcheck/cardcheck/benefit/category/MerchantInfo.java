package com.cardcheck.cardcheck.benefit.category;

/** AI 카테고리 분류에 넘길 가맹점 정보 한 건 (거래 하나에 대응). */
public record MerchantInfo(String merchantName, String merchantType) {
}
