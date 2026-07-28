package com.cukkoo.beforeyouclick.client.preview;

import java.util.concurrent.atomic.AtomicLong;

public final class PreviewDebugCounters {
    static final AtomicLong CHAIN_SIMULATIONS = new AtomicLong();
    static final AtomicLong RAY_MARCHES = new AtomicLong();
    static final AtomicLong CACHE_HITS = new AtomicLong();
    static final AtomicLong CACHE_MISSES = new AtomicLong();
    static final AtomicLong GEOMETRY_REBUILDS = new AtomicLong();

    private PreviewDebugCounters() {}

    public static void geometryRebuilt() {
        GEOMETRY_REBUILDS.incrementAndGet();
    }

    public static void reset() {
        CHAIN_SIMULATIONS.set(0);
        RAY_MARCHES.set(0);
        CACHE_HITS.set(0);
        CACHE_MISSES.set(0);
        GEOMETRY_REBUILDS.set(0);
    }

    public static long geometryRebuilds() {
        return GEOMETRY_REBUILDS.get();
    }
}
