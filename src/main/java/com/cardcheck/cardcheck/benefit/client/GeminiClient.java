package com.cardcheck.cardcheck.benefit.client;

import com.cardcheck.cardcheck.benefit.exception.BenefitParsingException;
import com.cardcheck.cardcheck.config.GeminiProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import java.util.Base64;

/**
 * Google Gemini generateContent REST API 호출 래퍼. system/user 프롬프트를 받아 응답 텍스트를 반환한다.
 * ClaudeClient와 동일한 시그니처(complete(systemPrompt, userPrompt))를 유지해 서비스 계층 수정을 최소화한다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class GeminiClient {

    private static final RestClient REST_CLIENT = RestClient.create();

    private final GeminiProperties geminiProperties;
    private final ObjectMapper objectMapper;

    public String complete(String systemPrompt, String userPrompt) {
        ObjectNode body = buildRequestBody(systemPrompt, userPrompt, null, true);
        return callAndExtractText(body);
    }

    /**
     * 순수 자연어 문장 응답이 필요할 때 사용한다(예: 요약 문구). responseMimeType을 강제하지 않아,
     * Gemini가 {"message": "..."} 같은 JSON으로 감싸지 않고 문장 그대로를 반환하게 한다.
     */
    public String completePlainText(String systemPrompt, String userPrompt) {
        ObjectNode body = buildRequestBody(systemPrompt, userPrompt, null, false);
        return callAndExtractText(body);
    }

    /** PDF 원본(byte[])을 inline_data로 함께 보내, 텍스트 추출 없이 표/레이아웃까지 그대로 분석시킨다. */
    public String completeWithDocument(String systemPrompt, String userPrompt, byte[] pdfBytes) {
        ObjectNode body = buildRequestBody(systemPrompt, userPrompt, pdfBytes, true);
        return callAndExtractText(body);
    }

    private String callAndExtractText(ObjectNode body) {
        String uri = "%s/v1beta/models/%s:generateContent?key=%s"
                .formatted(geminiProperties.host(), geminiProperties.model(), geminiProperties.apiKey());

        String rawResponse;
        try {
            rawResponse = REST_CLIENT.post()
                    .uri(uri)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(String.class);
        } catch (RestClientResponseException e) {
            HttpStatusCode status = e.getStatusCode();
            log.error("Gemini API 호출 실패 (status={}): {}", status, e.getResponseBodyAsString());
            if (status.value() == 401 || status.value() == 403) {
                throw new BenefitParsingException("Gemini API 인증에 실패했습니다. GEMINI_API_KEY를 확인해주세요.");
            }
            if (status.value() == 429) {
                throw new BenefitParsingException("Gemini API 요청 한도를 초과했습니다. 잠시 후 다시 시도하거나 수동으로 입력해주세요.");
            }
            throw new BenefitParsingException("AI 모델 호출에 실패했습니다. 잠시 후 다시 시도하거나 수동으로 입력해주세요.");
        } catch (RuntimeException e) {
            log.error("Gemini API 호출 실패", e);
            throw new BenefitParsingException("AI 모델 호출에 실패했습니다. 잠시 후 다시 시도하거나 수동으로 입력해주세요.");
        }

        String text = extractText(rawResponse);
        if (text.isEmpty()) {
            throw new BenefitParsingException("AI 모델이 빈 응답을 반환했습니다. 다시 시도하거나 수동으로 입력해주세요.");
        }
        return text;
    }

    private ObjectNode buildRequestBody(String systemPrompt, String userPrompt, byte[] pdfBytes, boolean jsonResponse) {
        ObjectNode root = objectMapper.createObjectNode();

        ObjectNode systemInstruction = root.putObject("system_instruction");
        ArrayNode systemParts = systemInstruction.putArray("parts");
        systemParts.addObject().put("text", systemPrompt);

        ArrayNode contents = root.putArray("contents");
        ObjectNode userContent = contents.addObject();
        userContent.put("role", "user");
        ArrayNode userParts = userContent.putArray("parts");
        userParts.addObject().put("text", userPrompt);

        if (pdfBytes != null) {
            ObjectNode inlineData = userParts.addObject().putObject("inline_data");
            inlineData.put("mime_type", "application/pdf");
            inlineData.put("data", Base64.getEncoder().encodeToString(pdfBytes));
        }

        ObjectNode generationConfig = root.putObject("generationConfig");
        generationConfig.put("maxOutputTokens", geminiProperties.maxTokens());
        if (jsonResponse) {
            generationConfig.put("responseMimeType", "application/json");
        }

        return root;
    }

    private String extractText(String rawResponse) {
        JsonNode root;
        try {
            root = objectMapper.readTree(rawResponse);
        } catch (Exception e) {
            log.error("Gemini 응답 파싱 실패: {}", rawResponse, e);
            throw new BenefitParsingException("AI 응답을 해석할 수 없습니다. 다시 시도하거나 수동으로 입력해주세요.");
        }

        JsonNode candidates = root.get("candidates");
        if (candidates == null || !candidates.isArray() || candidates.isEmpty()) {
            log.error("Gemini 응답에 candidates가 없음: {}", rawResponse);
            throw new BenefitParsingException("AI 모델이 빈 응답을 반환했습니다. 다시 시도하거나 수동으로 입력해주세요.");
        }

        JsonNode parts = candidates.get(0).path("content").path("parts");
        StringBuilder sb = new StringBuilder();
        if (parts.isArray()) {
            for (JsonNode part : parts) {
                JsonNode textNode = part.get("text");
                if (textNode != null && !textNode.isNull()) {
                    sb.append(textNode.asString());
                }
            }
        }
        return sb.toString().trim();
    }
}
