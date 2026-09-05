package com.cardcheck.cardcheck.recommendation.service;

import com.cardcheck.cardcheck.benefit.entity.CardProduct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * 보유 카드(Card.cardName)와 혜택 카탈로그(CardProduct.productName)를 매칭한다.
 *
 * CODEF/카드사/카탈로그 등록 방식마다 표기가 서로 달라서 완전 일치(equals)로는 대부분 매칭에 실패한다.
 * 예: 보유 카드 "IBK 나라사랑카드IBK기업은행"(카드명 뒤에 발급은행명이 공백 없이 붙음) vs.
 *     카탈로그 "IBK 나라사랑카드(체크)"(카드 종류 표기가 괄호로 붙음).
 * 이런 표기 차이를 정규화(normalize)로 제거한 뒤 비교한다.
 */
@Slf4j
@Component
public class CardMatchingService {

    /** 괄호와 그 안의 내용을 전부 제거한다. 예: "IBK 나라사랑카드(체크)" -> "IBK 나라사랑카드" */
    private static final Pattern PARENTHESES_PATTERN = Pattern.compile("[\\(（][^)）]*[\\)）]");

    /** 공백(전각 공백 포함) 전부 제거. */
    private static final Pattern WHITESPACE_PATTERN = Pattern.compile("[\\s\\u3000]+");

    /** "카드"라는 단어. 이 단어가 처음 나오는 지점까지만 남기고 그 뒤(발급은행명 등)는 잘라낸다. */
    private static final String CARD_SUFFIX_KEYWORD = "카드";

    /**
     * cardName(보유 카드명)과 카탈로그 목록을 매칭한다.
     * 1차: 정규화 없이 완전 일치(대소문자 무시) 시도, 실패하면
     * 2차: 정규화(공백/괄호 내용/"카드" 뒤 접미사 제거) 후 서로 포함 관계인지로 재시도한다.
     * 매칭 시도 결과는 원인 추적을 위해 로그로 남긴다.
     */
    public Optional<CardProduct> findMatchingProduct(String cardName, List<CardProduct> catalog) {
        if (cardName == null || cardName.isBlank()) {
            log.debug("카드 매칭 스킵: 카드명이 비어있음");
            return Optional.empty();
        }

        // 1차: 정확히 일치(대소문자 무시)
        for (CardProduct product : catalog) {
            if (cardName.trim().equalsIgnoreCase(product.getProductName().trim())) {
                log.debug("카드 매칭 성공(완전 일치): ownedCardName='{}' <-> catalogProductName='{}'",
                        cardName, product.getProductName());
                return Optional.of(product);
            }
        }

        // 2차: 정규화 후 서로 포함 관계(느슨한 매칭)
        String normalizedCardName = normalize(cardName);
        for (CardProduct product : catalog) {
            String normalizedProductName = normalize(product.getProductName());
            boolean matched = !normalizedCardName.isEmpty() && !normalizedProductName.isEmpty()
                    && (normalizedCardName.contains(normalizedProductName) || normalizedProductName.contains(normalizedCardName));
            log.debug("카드 매칭 시도(느슨한 매칭): ownedCardName='{}' (정규화='{}') vs catalogProductName='{}' (정규화='{}') -> {}",
                    cardName, normalizedCardName, product.getProductName(), normalizedProductName, matched ? "매칭됨" : "매칭 안됨");
            if (matched) {
                log.info("카드 매칭 성공(느슨한 매칭): ownedCardName='{}' -> catalogProductName='{}'",
                        cardName, product.getProductName());
                return Optional.of(product);
            }
        }

        log.warn("카드 매칭 실패: ownedCardName='{}' (정규화='{}')와 일치하는 카탈로그 상품을 찾지 못함. "
                        + "이 카드는 '혜택 정보 없음'으로 계산에서 제외됩니다.",
                cardName, normalizedCardName);
        return Optional.empty();
    }

    /**
     * 공백 제거 -> 괄호(및 내용) 제거 -> 소문자 변환 -> "카드" 단어가 처음 나오는 지점까지만 남기고
     * 뒤에 붙은 발급은행명 등 접미사 제거. "카드"라는 단어가 없으면 접미사 제거는 건너뛴다.
     */
    private String normalize(String value) {
        if (value == null) {
            return "";
        }
        String result = value.trim();
        result = PARENTHESES_PATTERN.matcher(result).replaceAll("");
        result = WHITESPACE_PATTERN.matcher(result).replaceAll("");
        result = result.toLowerCase();

        int cardKeywordIndex = result.indexOf(CARD_SUFFIX_KEYWORD);
        if (cardKeywordIndex >= 0) {
            result = result.substring(0, cardKeywordIndex + CARD_SUFFIX_KEYWORD.length());
        }
        return result;
    }
}
