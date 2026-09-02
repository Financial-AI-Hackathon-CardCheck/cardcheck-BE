package com.cardcheck.cardcheck.benefit.category;

import java.util.List;

/**
 * 카테고리 분류 규칙 하나.
 * targetField가 가리키는 값(가맹점명 또는 가맹점업종)에 keywords가 전부(AND) 포함되면 category로 판정한다.
 * "A 또는 B 포함"처럼 OR로 묶고 싶은 경우는, 같은 category를 가진 규칙을 여러 개(각각 keywords 1~n개) 나열하면 된다.
 */
public record CategoryRule(
        TargetField targetField,
        List<String> keywords,
        MerchantCategory category
) {

    /** 어떤 원본 필드를 기준으로 매칭할지. */
    public enum TargetField {
        MERCHANT_NAME,
        MERCHANT_TYPE
    }

    public static CategoryRule ofName(MerchantCategory category, String... keywords) {
        return new CategoryRule(TargetField.MERCHANT_NAME, List.of(keywords), category);
    }

    public static CategoryRule ofType(MerchantCategory category, String... keywords) {
        return new CategoryRule(TargetField.MERCHANT_TYPE, List.of(keywords), category);
    }

    /** normalizedName/normalizedType 중 targetField에 해당하는 값에 keywords가 전부 포함되는지 확인한다. */
    public boolean matches(String normalizedName, String normalizedType) {
        String target = targetField == TargetField.MERCHANT_NAME ? normalizedName : normalizedType;
        if (target == null || target.isEmpty()) {
            return false;
        }
        return keywords.stream().allMatch(target::contains);
    }
}
