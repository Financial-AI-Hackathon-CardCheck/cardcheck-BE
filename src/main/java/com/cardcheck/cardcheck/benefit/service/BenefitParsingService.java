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

        Long minSpend = asLong(root.get("minSpend"), 0L);
        List<BenefitItem> benefits = extractBenefits(root.get("benefits"));

        return new ParsedBenefitResponse(cardName, organization, minSpend, benefits);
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
                - minSpend는 전월실적 최소금액을 원 단위 정수로 표기합니다. 조건이 없으면 0.
                - 같은 카테고리가 여러 번 나오면 대표값 하나로 합칩니다.
                - 반드시 아래 JSON 형식으로만 응답하세요. JSON 외의 설명, 코드블록 마크다운(```), 주석을 절대 포함하지 마세요.

                출력 형식:
                {
                  "minSpend": 300000,
                  "benefits": [
                    {"category": "카페", "discountRate": 10, "monthlyCap": 5000},
                    {"category": "대중교통", "discountRate": 10, "monthlyCap": null}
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
                위 규칙에 따라 JSON으로 구조화해주세요.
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
            benefits.add(new BenefitItem(category, discountRate, monthlyCap));
        }
        return benefits;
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
