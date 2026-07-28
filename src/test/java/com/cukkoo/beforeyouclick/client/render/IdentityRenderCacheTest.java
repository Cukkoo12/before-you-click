package com.cukkoo.beforeyouclick.client.render;

import com.cukkoo.beforeyouclick.client.preview.PreviewDebugCounters;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class IdentityRenderCacheTest {
    @Test
    void geometryRebuildsOnlyWhenResultIdentityChangesOrCacheClears() {
        IdentityRenderCache<Object, Integer> cache = new IdentityRenderCache<>();
        PreviewDebugCounters.reset();
        AtomicInteger rebuilds = new AtomicInteger();
        java.util.function.Supplier<Integer> factory = () -> {
            PreviewDebugCounters.geometryRebuilt();
            return rebuilds.incrementAndGet();
        };
        Object first = new Object();
        assertEquals(1, cache.get(first, 1L, factory));
        for (int frame = 0; frame < 100; frame++) {
            assertEquals(1, cache.get(first, 1L, factory));
        }
        assertEquals(1, PreviewDebugCounters.geometryRebuilds());
        assertEquals(2, cache.get(first, 2L, factory));
        assertEquals(2, cache.get(first, 2L, factory));
        assertEquals(3, cache.get(new Object(), 2L, factory));
        cache.clear();
        assertEquals(4, cache.get(first, 2L, factory));
        assertEquals(4, PreviewDebugCounters.geometryRebuilds());
    }
}
