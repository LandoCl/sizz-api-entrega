package com.zigzag.sizz.common;

import java.util.UUID;

public final class UuidV7 {
    private UuidV7() {}

    public static UUID generate() {
        var random = UUID.randomUUID();
        // RFC 9562: Unix milliseconds, version 7, 74 random bits and the RFC variant.
        long mostSignificant = (System.currentTimeMillis() << 16) | 0x7000L
                | (random.getMostSignificantBits() & 0x0fffL);
        return new UUID(mostSignificant, random.getLeastSignificantBits());
    }
}
