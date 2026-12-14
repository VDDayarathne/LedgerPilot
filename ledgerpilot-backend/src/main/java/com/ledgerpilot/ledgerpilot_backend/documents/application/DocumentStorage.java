package com.ledgerpilot.ledgerpilot_backend.documents.application;

public interface DocumentStorage {
    void write(String key, byte[] content);
    byte[] read(String key);
    void removeUncommitted(String key);
}
