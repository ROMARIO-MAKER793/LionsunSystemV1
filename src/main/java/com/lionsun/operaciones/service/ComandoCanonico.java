package com.lionsun.operaciones.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import tools.jackson.databind.json.JsonMapper;

/** Versioned positional schema: order, nulls, types and UTF-8 are explicit. */
public final class ComandoCanonico {
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private ComandoCanonico() {}

    public static byte[] hash(String type, Object... fields) {
        try {
            String canonical = JSON.writeValueAsString(Arrays.asList(1, type, Arrays.asList(fields)));
            return MessageDigest.getInstance("SHA-256").digest(canonical.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }

    public static String text(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.strip();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
