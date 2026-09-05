package com.cardcheck.cardcheck.benefit.service;

import com.cardcheck.cardcheck.benefit.client.GeminiClient;
import com.cardcheck.cardcheck.benefit.dto.BenefitItem;
import com.cardcheck.cardcheck.benefit.dto.BenefitParseRequest;
import com.cardcheck.cardcheck.benefit.dto.ParsedBenefitResponse;
import com.cardcheck.cardcheck.benefit.exception.BenefitParsingException;
import com.cardcheck.cardcheck.benefit.category.MerchantCategory;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 약관 원문 텍스트를 LLM에 보내 카테고리별 혜택(할인율/월한도/전월실적)을 추출한다.
 * 결과는 저장하지 않고 반환만 하며(사람 검수 단계), 카테고리는 반드시 16개 체계 중 하나로 정규화한다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BenefitParsingService {

    private static final Set<String> VALID_CATEGORIES = Arrays.stream(MerchantCategory.values())
            .map(MerchantCategory::getDisplayName)
            .collect(Collectors.toCollection(LinkedHashSet::new));

    private final GeminiClient geminiClient;
    private final ObjectMapper objectMapper;

    public ParsedBenefitResponse parse(BenefitParseRequest request) {
        String systemPrompt = buildSystemPrompt();
        String userPrompt = buildUserPrompt(request.cardName(), request.rawText());

        String rawResponse = geminiClient.complete(systemPrompt, userPrompt);
        return buildParsedResponse(rawResponse, request.cardName(), request.organization());
    }

    /** PDF 원본을 그대로 Gemini에 보내 분석한다(텍스트 추출 없이 표/레이아웃까지 인식). */
    public ParsedBenefitResponse parseFromPdf(String cardName, String organization, byte[] pdfBytes) {
        String systemPrompt = buildSystemPrompt();
        String userPrompt = buildPdfUserPrompt(cardName);

        String rawResponse = geminiClient.completeWithDocument(systemPrompt, userPrompt, pdfBytes);
        return buildParsedResponse(rawResponse, cardName, organization);
    }

    private ParsedBenefitResponse buildParsedResponse(String rawResponse, String cardName, String organization) {
        JsonNode root = parseJson(rawResponse);

        List<BenefitItem> benefits = extractBenefits(root.get("benefits"));
        // 카드 전체 minSpend는 AI 응답을 그대로 믿지 않고, "이 카드를 쓰기 위한 가장 낮은 실적 조건"이 되도록
        // 실제 저장될 혜택 항목별 minSpend 중 최솟값으로 코드에서 직접 계산한다(항목별 실적 구간이 여러 개인 카드 대응).
        Long minSpend = resolveCardMinSpend(root.get("minSpend"), benefits);

        return new ParsedBenefitResponse(cardName, organization, minSpend, benefits);
    }

    /** 혜택 항목이 하나라도 있으면 그 중 최소 minSpend를, 없으면 AI가 응답한 카드 전체 minSpend(없으면 0)를 사용한다. */
    private Long resolveCardMinSpend(JsonNode rootMinSpendNode, List<BenefitItem> benefits) {
        return benefits.stream()
                .map(BenefitItem::minSpend)
                .filter(java.util.Objects::nonNull)
                .min(Long::compareTo)
                .orElseGet(() -> asLong(rootMinSpendNode, 0L));
    }

    private String buildSystemPrompt() {
        String categoryList = String.join(", ", VALID_CATEGORIES);
        return """
                당신은 한국 신용카드 약관/혜택 텍스트를 구조화하는 도우미입니다.
                입력된 카드 약관 원문에서 카테고리별 할인 혜택과 전월실적 조건을 추출합니다.

                아래 16개 카테고리 목록:
                [%s]

                반드시 지켜야 할 규칙(매우 중요):
                - category 값은 반드시 위 16개 목록에 있는 문자열과 정확히 하나만 일치해야 합니다.
                - 목록에 없는 새로운 카테고리명을 절대 만들어내지 마세요. 목록에 있는 표현을 한 글자도 바꾸지 말고
                  그대로("카페", "온라인쇼핑", "OTT/구독" 등 대소문자/띄어쓰기/기호까지) 사용하세요.
                - 원문 표현이 애매하면 가장 가까운 카테고리로, 정말 어디에도 맞지 않으면 반드시 "기타"로 분류하세요.
                  "기타"도 목록에 포함된 정식 카테고리이니 임의의 다른 이름을 만들지 마세요.
                - discountRate는 할인율을 숫자(%%)로만 표기합니다. 예: 10%% 할인 -> 10, 0.5%% 적립 -> 0.5
                - monthlyCap은 월 할인/적립 한도를 원 단위 정수로 표기합니다. 한도 정보가 없으면 null.
                - minSpend는 이 혜택 "항목 하나"에 적용되는 전월실적 최소금액을 원 단위 정수로 표기합니다.
                  카드 전체에 실적 구간이 여러 개인 경우(예: "전월실적 8만원 이상 A,B,C 혜택 / 20만원 이상 D,E,F 혜택")
                  각 혜택 항목이 실제로 속한 구간의 금액을 정확히 넣으세요(A,B,C는 80000, D,E,F는 200000).
                  실적 조건이 아예 없는 카드/항목이면 0으로 표기합니다.
                - eligibleMerchants는 해당 혜택 항목이 적용되는 대상 가맹점명/브랜드명 목록입니다.
                  원문에 언급된 가맹점명/브랜드명을 그대로(줄임말도 원문 표기 그대로) 배열로 담으세요.
                  예: "온라인쇼핑 - 쿠팡, G마켓, 옥션, 11번가에서만 0.6%% 할인" -> ["쿠팡","G마켓","옥션","11번가"]
                  원문에 "전 가맹점", "모든 카페", "업종 내 모든 가맹점" 처럼 대상 제한이 없다고 명시되어 있거나
                  특정 가맹점 언급이 전혀 없으면 eligibleMerchants는 반드시 빈 배열 []로 응답하세요.
                  카테고리 자체(예: "카페", "온라인쇼핑")를 eligibleMerchants에 넣지 마세요. 가맹점명/브랜드명만 넣으세요.
                - 같은 category 값을 가진 항목이 여러 개 나올 수 있습니다. 동일한 카테고리에 속하더라도
                  할인율, 월 한도, 실적 조건, 대상 가맹점 중 하나라도 다르면 절대 하나로 합치지 말고
                  별도의 benefits 항목으로 각각 출력하세요. 예를 들어 "편의점(CU,GS25) 10%% 할인, 월 1만원 한도"와
                  "군마트(PX) 10%% 할인"은 둘 다 category="편의점"이지만 대상 가맹점이 다르므로 서로 다른
                  두 개의 항목으로 각각 출력해야 합니다.
                - 원문에 있는 모든 개별 혜택 항목을 빠짐없이 나열하세요. 항목을 다 뽑았다고 판단되면,
                  원문을 처음부터 다시 훑어보며 빠뜨린 항목이 없는지 스스로 재확인한 뒤 최종 응답하세요.
                - 각 혜택 항목의 discountRate/monthlyCap/minSpend를 추출할 때는 항목을 하나씩 순서대로 처리하고,
                  반드시 그 항목 바로 옆이나 아래에 붙어있는 숫자만 사용하세요. 다른 항목에 속한 숫자를
                  가져와 쓰거나 항목끼리 숫자를 뒤바꿔서(예: 편의점 한도와 통신비 한도를 교차 매칭) 넣지 마세요.
                - 반드시 아래 JSON 형식으로만 응답하세요. JSON 외의 설명, 코드블록 마크다운(```), 주석을 절대 포함하지 마세요.

                출력 형식:
                {
                  "minSpend": 300000,
                  "benefits": [
                    {"category": "카페", "discountRate": 10, "monthlyCap": 5000, "minSpend": 300000, "eligibleMerchants": []},
                    {"category": "온라인쇼핑", "discountRate": 0.6, "monthlyCap": null, "minSpend": 300000, "eligibleMerchants": ["쿠팡", "G마켓", "옥션", "11번가"]},
                    {"category": "편의점", "discountRate": 10, "monthlyCap": 10000, "minSpend": 80000, "eligibleMerchants": ["CU", "GS25"]},
                    {"category": "편의점", "discountRate": 10, "monthlyCap": null, "minSpend": 80000, "eligibleMerchants": ["군마트", "PX"]}
                  ]
                }
                """.formatted(categoryList);
    }

    private String buildUserPrompt(String cardName, String rawText) {
        return """
                카드명: %s
                아래는 이 카드의 약관/혜택 원문입니다. 위 규칙에 따라 JSON으로 구조화해주세요.

                ---
                %s
                ---
                """.formatted(cardName, rawText);
    }

    private String buildPdfUserPrompt(String cardName) {
        return """
                카드명: %s
                첨부된 PDF는 이 카드의 약관/혜택 안내 문서입니다. 표와 레이아웃을 포함해 문서 전체를 분석하여
                위 규칙에 따라 JSON으로 구조화해주세요. 표에 실적 구간이 여러 개로 나뉘어 있으면 각 구간에
                속한 혜택 항목을 정확히 구분하고, 표의 모든 행(작은 글씨의 개별 가맹점 항목 포함)을 빠짐없이
                반영해주세요.
                """.formatted(cardName);
    }

    private JsonNode parseJson(String rawResponse) {
        String json = extractJsonObject(rawResponse);
        try {
            return objectMapper.readTree(json);
        } catch (Exception e) {
            log.error("LLM 응답 JSON 파싱 실패: {}", rawResponse, e);
            throw new BenefitParsingException("AI가 올바른 형식으로 응답하지 않았습니다. 다시 시도하거나 수동으로 입력해주세요.");
        }
    }

    /** 응답에 마크다운 코드블록이나 설명이 섞여도 첫 '{'부터 마지막 '}'까지를 JSON으로 간주한다. */
    private String extractJsonObject(String raw) {
        int start = raw.indexOf('{');
        int end = raw.lastIndexOf('}');
        if (start < 0 || end < 0 || end < start) {
            throw new BenefitParsingException("AI 응답에서 JSON을 찾을 수 없습니다. 다시 시도하거나 수동으로 입력해주세요.");
        }
        return raw.substring(start, end + 1);
    }

    private List<BenefitItem> extractBenefits(JsonNode benefitsNode) {
        List<BenefitItem> benefits = new ArrayList<>();
        if (benefitsNode == null || !benefitsNode.isArray()) {
            return benefits;
        }
        for (JsonNode node : benefitsNode) {
            BigDecimal discountRate = asBigDecimal(node.get("discountRate"));
            if (discountRate == null) {
                continue; // 할인율 없는 항목은 혜택으로 취급하지 않음
            }
            String category = normalizeCategory(node.get("category"));
            Long monthlyCap = asLong(node.get("monthlyCap"), null);
            Long itemMinSpend = asLong(node.get("minSpend"), 0L);
            List<String> eligibleMerchants = extractEligibleMerchants(node.get("eligibleMerchants"));
            benefits.add(new BenefitItem(category, discountRate, monthlyCap, itemMinSpend, eligibleMerchants));
        }
        return benefits;
    }

    /** 비어있거나 형식이 이상한 값은 "제한 없음"을 의미하는 빈 리스트로 처리한다. */
    private List<String> extractEligibleMerchants(JsonNode node) {
        List<String> merchants = new ArrayList<>();
        if (node == null || !node.isArray()) {
            return merchants;
        }
        for (JsonNode item : node) {
            if (item == null || item.isNull()) {
                continue;
            }
            String value = item.asString().trim();
            if (!value.isEmpty()) {
                merchants.add(value);
            }
        }
        return merchants;
    }

    /** 16개 카테고리 체계에 없는 값은 "기타"로 강제 매핑한다. */
    private String normalizeCategory(JsonNode node) {
        if (node == null || node.isNull()) {
            return MerchantCategory.ETC.getDisplayName();
        }
        String value = node.asString().trim();
        return VALID_CATEGORIES.contains(value) ? value : MerchantCategory.ETC.getDisplayName();
    }

    private BigDecimal asBigDecimal(JsonNode node) {
        if (node == null || node.isNull()) {
            return null;
        }
        try {
            return new BigDecimal(node.asString().trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private Long asLong(JsonNode node, Long defaultValue) {
        if (node == null || node.isNull()) {
            return defaultValue;
        }
        try {
            return Long.parseLong(node.asString().trim().replace(",", ""));
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }
}
