package com.ledgerpilot.ledgerpilot_backend.documents.config;

import java.net.URI;
import java.util.Base64;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("app.documents")
public record DocumentProperties(String storageRoot, String storageKey, String processorUrl, String sharedSecret, boolean workerEnabled) {
    public DocumentProperties {
        if (storageRoot == null || storageRoot.isBlank()) throw new IllegalArgumentException("Document storage root is required");
        if (storageKey == null || Base64.getDecoder().decode(storageKey).length != 32)
            throw new IllegalArgumentException("DOCUMENT_STORAGE_KEY must be a base64-encoded 32-byte key");
        if (sharedSecret == null || sharedSecret.getBytes(java.nio.charset.StandardCharsets.UTF_8).length < 32)
            throw new IllegalArgumentException("AI_SERVICE_SHARED_SECRET must contain at least 32 bytes");
        URI uri = URI.create(processorUrl);
        if (!"http".equals(uri.getScheme()) || !java.util.Set.of("localhost", "127.0.0.1", "[::1]").contains(uri.getHost()) || uri.getUserInfo() != null || uri.getQuery() != null || uri.getFragment() != null)
            throw new IllegalArgumentException("The local OCR processor must use an HTTP loopback URL");
    }
}
