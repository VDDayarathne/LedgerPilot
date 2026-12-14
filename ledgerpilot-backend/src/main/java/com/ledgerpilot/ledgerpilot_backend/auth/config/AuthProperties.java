package com.ledgerpilot.ledgerpilot_backend.auth.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("app.auth")
public record AuthProperties(String jwtSecret, String issuer, String audience, long accessTokenMinutes,
                             long refreshTokenDays,
                             boolean cookieSecure, String cookieSameSite, String frontendBaseUrl) {
    public AuthProperties {
        if (jwtSecret == null || jwtSecret.getBytes(java.nio.charset.StandardCharsets.UTF_8).length < 32)
            throw new IllegalArgumentException("AUTH_JWT_SECRET must contain at least 32 bytes.");
    }
}
