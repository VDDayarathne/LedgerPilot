package com.ledgerpilot.ledgerpilot_backend.documents.application;

import tools.jackson.databind.JsonNode;

public interface DocumentProcessor {
    record Input(String tenantId, String documentId, String jobId, String mediaType, String sha256, byte[] bytes) {}
    record Outcome(boolean ok, boolean safe, boolean retryable, String code, JsonNode result) {}
    Outcome extract(Input input);
}
