package com.cardcheck.cardcheck.card.client;

import com.cardcheck.cardcheck.card.client.dto.CodefResult;
import com.cardcheck.cardcheck.card.exception.CodefApiException;
import com.cardcheck.cardcheck.config.CodefProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;

/**
 * CODEF 상품 API(계정등록/보유카드조회/승인내역조회 등) 공통 호출기.
 * 매 호출마다 Authorization: Bearer {accessToken} 헤더를 붙여 {host}{path}로 POST한다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CodefApiClient {

    private static final RestClient REST_CLIENT = RestClient.create();

    private final CodefProperties codefProperties;
    private final CodefTokenClient codefTokenClient;
    private final ObjectMapper objectMapper;

    public <T> T post(String path, Object requestBody, Class<T> responseType) {
        String accessToken = codefTokenClient.getAccessToken();

        String rawBody;
        try {
            rawBody = REST_CLIENT.post()
                    .uri(codefProperties.host() + path)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(requestBody)
                    .retrieve()
                    .body(String.class);
        } catch (RestClientException e) {
            log.error("CODEF API 호출 실패: {}", path, e);
            throw new CodefApiException("카드사 서버 호출에 실패했습니다.");
        }

        String decoded = decodeIfUrlEncoded(rawBody);

        // CODEF는 실패 응답일 때 data가 정상 응답과 다른 모양(배열 대신 {} 등)으로 내려오는 경우가 있어서,
        // result만 먼저 확인해서 실패면 data를 파싱하기 전에 예외를 던진다.
        JsonNode root;
        try {
            root = objectMapper.readTree(decoded);
        } catch (Exception e) {
            log.error("CODEF 응답 파싱 실패: {}", decoded, e);
            throw new CodefApiException("카드사 응답을 해석할 수 없습니다.");
        }

        JsonNode resultNode = root.get("result");
        if (resultNode != null) {
            CodefResult result = objectMapper.convertValue(resultNode, CodefResult.class);
            if (!result.isSuccess()) {
                throw new CodefApiException(result.message());
            }
        }

        try {
            return objectMapper.readValue(decoded, responseType);
        } catch (Exception e) {
            log.error("CODEF 응답 파싱 실패: {}", decoded, e);
            throw new CodefApiException("카드사 응답을 해석할 수 없습니다.");
        }
    }

    /**
     * CODEF는 일부 응답을 URL 인코딩된 문자열로 내려주는 경우가 있어(한글 필드값 포함 시),
     * '{'로 시작하지 않는 응답은 디코딩을 시도한 뒤 사용한다.
     */
    private String decodeIfUrlEncoded(String body) {
        if (body == null || body.trim().startsWith("{") || body.trim().startsWith("[")) {
            return body;
        }
        try {
            return URLDecoder.decode(body, StandardCharsets.UTF_8);
        } catch (Exception e) {
            return body;
        }
    }
}
