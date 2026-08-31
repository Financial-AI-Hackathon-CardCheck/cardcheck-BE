package com.cardcheck.cardcheck.card.client;

import com.cardcheck.cardcheck.card.client.dto.CodefTokenResponse;
import com.cardcheck.cardcheck.card.exception.CodefApiException;
import com.cardcheck.cardcheck.config.CodefProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;

/**
 * CODEF OAuth2 client_credentials 방식 access token 발급/캐싱.
 * 토큰은 만료 60초 전까지 재사용하고, 그 이후 요청 시 새로 발급받는다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CodefTokenClient {

    private static final RestClient REST_CLIENT = RestClient.create();

    private final CodefProperties codefProperties;
    private final ObjectMapper objectMapper;

    private volatile String cachedAccessToken;
    private volatile Instant expiresAt = Instant.EPOCH;

    public synchronized String getAccessToken() {
        if (cachedAccessToken != null && Instant.now().isBefore(expiresAt)) {
            return cachedAccessToken;
        }

        String credentials = codefProperties.clientId() + ":" + codefProperties.clientSecret();
        String basicAuth = Base64.getEncoder().encodeToString(credentials.getBytes(StandardCharsets.UTF_8));

        String rawBody;
        try {
            rawBody = REST_CLIENT.post()
                    .uri(codefProperties.oauthHost() + "/oauth/token")
                    .header(HttpHeaders.AUTHORIZATION, "Basic " + basicAuth)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body("grant_type=client_credentials&scope=read")
                    .retrieve()
                    .body(String.class);
        } catch (RestClientException e) {
            log.error("CODEF 토큰 발급 요청 실패", e);
            throw new CodefApiException("CODEF 인증 토큰 발급에 실패했습니다.");
        }

        CodefTokenResponse response;
        try {
            response = objectMapper.readValue(rawBody, CodefTokenResponse.class);
        } catch (Exception e) {
            log.error("CODEF 토큰 응답 파싱 실패: {}", rawBody, e);
            throw new CodefApiException("CODEF 인증 토큰 응답을 해석할 수 없습니다.");
        }

        this.cachedAccessToken = response.accessToken();
        this.expiresAt = Instant.now().plusSeconds(Math.max(response.expiresIn() - 60, 60));
        return cachedAccessToken;
    }
}
