package com.zigzag.sizz.common;

import static org.junit.jupiter.api.Assertions.*;

import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class UuidV7Test {
    @Test
    void usesCurrentUnixMillisecondsAndRfcVersionAndVariant() {
        long before = System.currentTimeMillis();
        var id = UuidV7.generate();
        long after = System.currentTimeMillis();

        assertEquals(7, id.version());
        assertEquals(2, id.variant());
        long timestamp = id.getMostSignificantBits() >>> 16;
        assertTrue(timestamp >= before && timestamp <= after);
    }

    @Test
    void concurrentGenerationProducesDistinctIds() {
        var ids = IntStream.range(0, 10_000).parallel().mapToObj(i -> UuidV7.generate()).toList();

        assertEquals(ids.size(), ids.stream().distinct().count());
        assertTrue(ids.stream().allMatch(id -> id.version() == 7 && id.variant() == 2));
    }
}
