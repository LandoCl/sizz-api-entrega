package com.zigzag.sizz.integration.k40;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
public class K40ApiKey {
    private final String configuredKey;

    public K40ApiKey(@Value("${integration.k40.api-key:}") String configuredKey) {
        this.configuredKey = configuredKey;
    }

    public void requireValid(String providedKey) {
        if (configuredKey.isBlank() || providedKey == null || !MessageDigest.isEqual(
                configuredKey.getBytes(StandardCharsets.UTF_8), providedKey.getBytes(StandardCharsets.UTF_8))) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Clave de integración K40 inválida");
        }
    }
}
