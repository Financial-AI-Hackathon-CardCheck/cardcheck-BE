package com.cardcheck.cardcheck.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * application.yaml의 jwt.* 설정을 바인딩한다.
 */
@ConfigurationProperties(prefix = "jwt")
public record JwtProperties(
        String secret,
        long accessTokenExpiration,
        long refreshTokenExpiration
) {
}
