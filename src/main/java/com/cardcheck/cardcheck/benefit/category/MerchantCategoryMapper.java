package com.cardcheck.cardcheck.benefit.category;

import org.springframework.stereotype.Component;

import java.util.List;

/**
 * CODEF 승인내역의 merchantName(가맹점명), merchantType(가맹점업종 원본값)을 우리 서비스 카테고리로 분류한다.
 *
 * 판정 순서(먼저 매치되는 규칙이 이김):
 * 1. 가맹점명 키워드 기반 예외 규칙 - merchantType이 부정확한 경우(예: 카카오택시가 "인터넷Mall"로 오는 경우)를
 *    가맹점명으로 먼저 보정한다.
 * 2. 가맹점업종 키워드 기반 규칙 - 공백을 제거하고 포함 여부로 판단한다 (카드사마다 "편 의 점"처럼 불규칙한
 *    공백이 섞여 오는 경우가 있어서).
 * 3. 둘 다 해당 없으면 기타.
 *
 * 카테고리나 키워드를 추가하려면 RULES 리스트에 CategoryRule.ofName(...)/ofType(...)을 추가하면 된다.
 * 리스트 순서가 우선순위이므로, 예외 규칙은 반드시 대응되는 일반 규칙보다 앞에 위치해야 한다.
 */
@Component
public class MerchantCategoryMapper {

    private static final List<CategoryRule> RULES = List.of(
            // ── 우선순위 1: 가맹점명 키워드 예외 처리 ──
            CategoryRule.ofName(MerchantCategory.PUBLIC_TRANSPORT, "카카오", "택시"),
            CategoryRule.ofName(MerchantCategory.PUBLIC_TRANSPORT, "카카오T"),
            CategoryRule.ofName(MerchantCategory.PUBLIC_TRANSPORT, "티머니"),
            CategoryRule.ofName(MerchantCategory.PUBLIC_TRANSPORT, "지바이크"),
            CategoryRule.ofName(MerchantCategory.PUBLIC_TRANSPORT, "킥보드"),
            CategoryRule.ofName(MerchantCategory.PUBLIC_TRANSPORT, "쏘카"),
            CategoryRule.ofName(MerchantCategory.PUBLIC_TRANSPORT, "그린카"),
            CategoryRule.ofName(MerchantCategory.CAFE, "스타벅스"),
            CategoryRule.ofName(MerchantCategory.CAFE, "이디야"),
            CategoryRule.ofName(MerchantCategory.CAFE, "투썸"),
            CategoryRule.ofName(MerchantCategory.CAFE, "컴포즈"),
            CategoryRule.ofName(MerchantCategory.CAFE, "빽다방"),
            CategoryRule.ofName(MerchantCategory.CAFE, "커피"),
            CategoryRule.ofName(MerchantCategory.DELIVERY_APP, "배달의민족"),
            CategoryRule.ofName(MerchantCategory.DELIVERY_APP, "요기요"),
            CategoryRule.ofName(MerchantCategory.DELIVERY_APP, "쿠팡이츠"),
            CategoryRule.ofName(MerchantCategory.DELIVERY_APP, "배달"),

            // ── 우선순위 2: 가맹점업종 키워드 ──
            CategoryRule.ofType(MerchantCategory.CAFE, "커피전문점"),
            CategoryRule.ofType(MerchantCategory.CAFE, "카페"),
            CategoryRule.ofType(MerchantCategory.CAFE, "다방"),
            CategoryRule.ofType(MerchantCategory.CONVENIENCE_STORE, "편의점"),
            CategoryRule.ofType(MerchantCategory.DELIVERY_APP, "배달앱"),
            CategoryRule.ofType(MerchantCategory.DELIVERY_APP, "음식배달"),
            CategoryRule.ofType(MerchantCategory.PUBLIC_TRANSPORT, "택시"),
            CategoryRule.ofType(MerchantCategory.PUBLIC_TRANSPORT, "버스"),
            CategoryRule.ofType(MerchantCategory.PUBLIC_TRANSPORT, "지하철"),
            CategoryRule.ofType(MerchantCategory.PUBLIC_TRANSPORT, "하이패스"),
            CategoryRule.ofType(MerchantCategory.PUBLIC_TRANSPORT, "주차장"),
            CategoryRule.ofType(MerchantCategory.ONLINE_SHOPPING, "인터넷Mall"),
            CategoryRule.ofType(MerchantCategory.GAS_STATION, "주유소"),
            CategoryRule.ofType(MerchantCategory.GAS_STATION, "LPG충전소"),
            CategoryRule.ofType(MerchantCategory.TELECOM, "이동통신"),
            CategoryRule.ofType(MerchantCategory.TELECOM, "이동통신요금"),
            CategoryRule.ofType(MerchantCategory.OTT_SUBSCRIPTION, "인터넷P/G"),
            CategoryRule.ofType(MerchantCategory.UTILITIES, "관리비"),
            CategoryRule.ofType(MerchantCategory.UTILITIES, "공과금"),
            CategoryRule.ofType(MerchantCategory.UTILITIES, "도시가스"),
            CategoryRule.ofType(MerchantCategory.UTILITIES, "전기요금"),
            CategoryRule.ofType(MerchantCategory.UTILITIES, "수도요금"),
            CategoryRule.ofType(MerchantCategory.CULTURE, "영화관"),
            CategoryRule.ofType(MerchantCategory.CULTURE, "공연장"),
            CategoryRule.ofType(MerchantCategory.CULTURE, "노래방"),
            CategoryRule.ofType(MerchantCategory.CULTURE, "기타레져업"),
            CategoryRule.ofType(MerchantCategory.CULTURE, "PC방"),
            CategoryRule.ofType(MerchantCategory.HOSPITAL_PHARMACY, "병원"),
            CategoryRule.ofType(MerchantCategory.HOSPITAL_PHARMACY, "의원"),
            CategoryRule.ofType(MerchantCategory.HOSPITAL_PHARMACY, "약국"),
            CategoryRule.ofType(MerchantCategory.HOSPITAL_PHARMACY, "한의원"),
            CategoryRule.ofType(MerchantCategory.DEPARTMENT_STORE, "백화점"),
            CategoryRule.ofType(MerchantCategory.DINING, "일반한식"),
            CategoryRule.ofType(MerchantCategory.DINING, "서양음식"),
            CategoryRule.ofType(MerchantCategory.DINING, "중국음식"),
            CategoryRule.ofType(MerchantCategory.DINING, "일식"),
            CategoryRule.ofType(MerchantCategory.DINING, "분식"),
            CategoryRule.ofType(MerchantCategory.DINING, "스넥"),
            CategoryRule.ofType(MerchantCategory.DINING, "치킨"),
            CategoryRule.ofType(MerchantCategory.DINING, "피자"),
            CategoryRule.ofType(MerchantCategory.MART, "슈퍼마켓"),
            CategoryRule.ofType(MerchantCategory.MART, "대형마트"),
            CategoryRule.ofType(MerchantCategory.MART, "마트"),
            CategoryRule.ofType(MerchantCategory.CAFETERIA, "위탁급식업")
    );

    public MerchantCategory classify(String merchantName, String merchantType) {
        String normalizedName = normalize(merchantName);
        String normalizedType = normalize(merchantType);

        return RULES.stream()
                .filter(rule -> rule.matches(normalizedName, normalizedType))
                .map(CategoryRule::category)
                .findFirst()
                .orElse(MerchantCategory.ETC);
    }

    /** 카드사마다 불규칙하게 섞여 오는 공백("편 의 점" 등)을 제거한다. */
    private String normalize(String raw) {
        return raw == null ? "" : raw.replaceAll("\\s+", "");
    }
}
