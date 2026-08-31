package com.cardcheck.cardcheck.card.client.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * CODEF OAuth 토큰 발급(POST {oauthHost}/oauth/token) 응답.
 */
public record CodefTokenResponse(
        @JsonProperty("access_token") String accessToken,
        @JsonProperty("token_type") String tokenType,
        @JsonProperty("expires_in") long expiresIn,
        String scope
) {
}
