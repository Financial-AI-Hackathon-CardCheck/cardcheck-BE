package com.cardcheck.cardcheck.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * application.yaml의 codef.* 설정을 바인딩한다.
 */
@ConfigurationProperties(prefix = "codef")
public record CodefProperties(
        String publicKey,
        String clientId,
        String clientSecret,
        String host,
        String oauthHost
) {
}
