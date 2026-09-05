package com.cardcheck.cardcheck.benefit.category;

import com.cardcheck.cardcheck.benefit.client.GeminiClient;
import com.cardcheck.cardcheck.benefit.exception.BenefitParsingException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * CODEF 승인내역의 merchantName(가맹점명)/merchantType(가맹점업종 원본값)을 Gemini에게 실시간으로 판단시켜
 * 우리 서비스 16개 카테고리로 분류한다. (구 MerchantCategoryMapper의 정적 키워드 매핑을 대체)
 *
 * 한 번의 호출에 너무 많은 거래를 담으면 응답이 불안정해질 수 있어, CHUNK_SIZE 단위로 나눠서 여러 번 호출하고
 * 결과를 원래 순서대로 합쳐서 반환한다. 특정 배치가 AI 호출/파싱에 실패해도 그 배치만 전부 "기타"로 처리하고
 * 나머지 배치는 정상 진행한다(sync 전체를 막지 않기 위함).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CategoryClassificationService {

    private static final int CHUNK_SIZE = 30;

    private static final Set<String> VALID_CATEGORIES = Arrays.stream(MerchantCategory.values())
            .map(MerchantCategory::getDisplayName)
            .collect(Collectors.toCollection(LinkedHashSet::new));

    private final GeminiClient geminiClient;
    private final ObjectMapper objectMapper;

    /**
     * merchants와 동일한 순서/개수로 분류된 카테고리 목록을 반환한다.
     * (같은 가맹점명이 여러 번 나와도 순서 기반으로 안전하게 매칭하기 위해 Map이 아닌 List로 반환한다.)
     */
    public List<String> classifyMerchants(List<MerchantInfo> merchants) {
        List<String> results = new ArrayList<>(Collections.nCopies(merchants.size(), MerchantCategory.ETC.getDisplayName()));

        for (int start = 0; start < merchants.size(); start += CHUNK_SIZE) {
            int end = Math.min(start + CHUNK_SIZE, merchants.size());
            List<MerchantInfo> chunk = merchants.subList(start, end);
            List<String> chunkResult = classifyChunk(chunk);
            for (int i = 0; i < chunk.size(); i++) {
                results.set(start + i, chunkResult.get(i));
            }
        }

        return results;
    }

    /** 한 배치를 분류한다. 실패 시 배치 전체를 "기타"로 채워서 반환한다(예외를 던지지 않음). */
    private List<String> classifyChunk(List<MerchantInfo> chunk) {
        try {
            String systemPrompt = buildSystemPrompt();
            String userPrompt = buildUserPrompt(chunk);

            String rawResponse = geminiClient.complete(systemPrompt, userPrompt);
            return parseChunkResponse(rawResponse, chunk.size());
        } catch (BenefitParsingException e) {
            log.error("가맹점 카테고리 AI 분류 실패 ({}건, 전부 '기타'로 처리): {}", chunk.size(), e.getMessage());
            return defaultCategories(chunk.size());
        } catch (RuntimeException e) {
            log.error("가맹점 카테고리 AI 분류 중 예상치 못한 오류 ({}건, 전부 '기타'로 처리)", chunk.size(), e);
            return defaultCategories(chunk.size());
        }
    }

    private List<String> defaultCategories(int size) {
        return new ArrayList<>(Collections.nCopies(size, MerchantCategory.ETC.getDisplayName()));
    }

    private String buildSystemPrompt() {
        String categoryList = String.join(", ", VALID_CATEGORIES);
        return """
                당신은 한국 신용카드 승인내역의 가맹점을 분류하는 도우미입니다.
                입력으로 여러 건의 가맹점 정보(index, merchantName, merchantType)가 주어집니다.

                아래 16개 카테고리 목록:
                [%s]

                반드시 지켜야 할 규칙(매우 중요):
                - 각 건의 category 값은 반드시 위 16개 목록에 있는 문자열과 정확히 하나만 일치해야 합니다.
                - 목록에 없는 새로운 카테고리명을 절대 만들어내지 마세요. 목록에 있는 표현을 한 글자도 바꾸지 말고
                  그대로("카페", "온라인쇼핑", "OTT/구독" 등 대소문자/띄어쓰기/기호까지) 사용하세요.
                - 애매하면 가장 가까운 카테고리로, 정말 어디에도 맞지 않으면 반드시 "기타"로 분류하세요.
                  "기타"도 목록에 포함된 정식 카테고리이니 임의의 다른 이름을 만들지 마세요.
                - merchantType(가맹점업종 원본값)을 우선 참고하되, merchantName(가맹점명)이 더 명확한 단서를 주면
                  (예: "카카오T"는 업종이 다르게 와도 대중교통) 그것을 우선하세요.
                - 입력받은 index를 그대로 사용해 응답하세요. 절대 index를 생략하거나 새로 만들지 마세요.
                - 반드시 아래 JSON 배열 형식으로만 응답하세요. 입력된 건수와 동일한 개수의 항목이 있어야 합니다.
                  JSON 외의 설명, 코드블록 마크다운(```), 주석을 절대 포함하지 마세요.

                출력 형식:
                [
                  {"index": 0, "category": "카페"},
                  {"index": 1, "category": "대중교통"}
                ]
                """.formatted(categoryList);
    }

    private String buildUserPrompt(List<MerchantInfo> chunk) {
        StringBuilder sb = new StringBuilder("다음 가맹점 정보를 각각 분류해주세요.\n\n");
        for (int i = 0; i < chunk.size(); i++) {
            MerchantInfo info = chunk.get(i);
            sb.append("index: %d, merchantName: %s, merchantType: %s%n"
                    .formatted(i, info.merchantName(), info.merchantType() == null ? "" : info.merchantType()));
        }
        return sb.toString();
    }

    private List<String> parseChunkResponse(String rawResponse, int expectedSize) {
        String json = extractJsonArray(rawResponse);
        JsonNode root;
        try {
            root = objectMapper.readTree(json);
        } catch (Exception e) {
            log.error("가맹점 분류 응답 JSON 파싱 실패: {}", rawResponse, e);
            return defaultCategories(expectedSize);
        }

        if (!root.isArray()) {
            log.error("가맹점 분류 응답이 JSON 배열이 아님: {}", rawResponse);
            return defaultCategories(expectedSize);
        }

        List<String> results = defaultCategories(expectedSize);
        for (JsonNode node : root) {
            int index = node.path("index").asInt(-1);
            if (index < 0 || index >= expectedSize) {
                continue; // 범위를 벗어난 index는 무시(해당 건은 기본값 "기타" 유지)
            }
            String category = node.path("category").asString(null);
            results.set(index, normalizeCategory(category));
        }
        return results;
    }

    /** 16개 카테고리 체계에 없는 값은 "기타"로 강제 매핑한다. */
    private String normalizeCategory(String category) {
        if (category == null || category.isBlank()) {
            return MerchantCategory.ETC.getDisplayName();
        }
        String trimmed = category.trim();
        return VALID_CATEGORIES.contains(trimmed) ? trimmed : MerchantCategory.ETC.getDisplayName();
    }

    /** 응답에 마크다운 코드블록이나 설명이 섞여도 첫 '['부터 마지막 ']'까지를 JSON으로 간주한다. */
    private String extractJsonArray(String raw) {
        int start = raw.indexOf('[');
        int end = raw.lastIndexOf(']');
        if (start < 0 || end < 0 || end < start) {
            throw new BenefitParsingException("AI 응답에서 JSON 배열을 찾을 수 없습니다.");
        }
        return raw.substring(start, end + 1);
    }
}
