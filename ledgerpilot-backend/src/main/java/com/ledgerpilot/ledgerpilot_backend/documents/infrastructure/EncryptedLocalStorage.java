package com.ledgerpilot.ledgerpilot_backend.documents.infrastructure;

import com.ledgerpilot.ledgerpilot_backend.documents.application.DocumentStorage;
import com.ledgerpilot.ledgerpilot_backend.documents.config.DocumentProperties;
import org.springframework.stereotype.Component;
import javax.crypto.Cipher;
import javax.crypto.spec.*;
import java.nio.file.*;
import java.security.SecureRandom;
import java.util.*;

@Component
public class EncryptedLocalStorage implements DocumentStorage {
    private final Path root;
    private final SecretKeySpec secret;
    private final SecureRandom random = new SecureRandom();
    public EncryptedLocalStorage(DocumentProperties p) {
        root = Path.of(p.storageRoot()).toAbsolutePath().normalize();
        secret = new SecretKeySpec(Base64.getDecoder().decode(p.storageKey()), "AES");
    }
    private Path path(String key) throws java.io.IOException {
        if (!key.matches("[a-f0-9-]{36}/[a-f0-9-]{36}\\.bin")) throw new IllegalArgumentException("Invalid storage key");
        Files.createDirectories(root);
        if (Files.isSymbolicLink(root)) throw new java.io.IOException("Unsafe storage root");
        Path file = root.resolve(key).normalize();
        Files.createDirectories(file.getParent());
        if (!file.getParent().toRealPath().startsWith(root.toRealPath()) || Files.isSymbolicLink(file))
            throw new java.io.IOException("Unsafe storage path");
        return file;
    }
    public void write(String key, byte[] content) {
        try {
            byte[] nonce = new byte[12]; random.nextBytes(nonce);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, secret, new GCMParameterSpec(128, nonce));
            cipher.updateAAD(key.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            byte[] encrypted = cipher.doFinal(content);
            byte[] output = new byte[nonce.length + encrypted.length];
            System.arraycopy(nonce, 0, output, 0, nonce.length); System.arraycopy(encrypted, 0, output, nonce.length, encrypted.length);
            Files.write(path(key), output, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
        } catch (Exception ex) { throw new IllegalStateException("Document storage write failed", ex); }
    }
    public byte[] read(String key) {
        try {
            Path file = path(key);
            long size = Files.size(file);
            if (size < 28 || size > 10 * 1024 * 1024 + 28) throw new java.io.IOException("Stored size limit");
            byte[] data = Files.readAllBytes(file);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, secret, new GCMParameterSpec(128, Arrays.copyOf(data, 12)));
            cipher.updateAAD(key.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return cipher.doFinal(data, 12, data.length - 12);
        } catch (Exception ex) { throw new IllegalStateException("Document storage read failed", ex); }
    }
    public void removeUncommitted(String key) {
        try { Files.deleteIfExists(path(key)); } catch (Exception ignored) { /* Orphan stays encrypted for operational cleanup. */ }
    }
}
