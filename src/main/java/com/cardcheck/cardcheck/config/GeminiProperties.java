package com.cardcheck.cardcheck.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * application.yaml의 gemini.* 설정을 바인딩한다.
 */
@ConfigurationProperties(prefix = "gemini")
public record GeminiProperties(
        String apiKey,
        String model,
        String host,
        long maxTokens
) {
}
