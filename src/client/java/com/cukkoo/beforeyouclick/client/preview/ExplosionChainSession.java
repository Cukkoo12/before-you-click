package com.cukkoo.beforeyouclick.client.preview;

import java.util.Objects;
import java.util.function.Supplier;

/** Retains incremental progress and the completed immutable result for one target fingerprint. */
final class ExplosionChainSession {
    private Object key;
    private ExplosionChainSimulator.Computation computation;
    private ExplosionChainSimulator.Environment environment;
    private ExplosionChainSimulator.Result cachedResult;

    ExplosionChainSimulator.Result update(
            Object requestedKey,
            Supplier<ExplosionChainSimulator.Computation> computationFactory,
            Supplier<ExplosionChainSimulator.Environment> environmentFactory,
            int eventsPerSlice
    ) {
        if (computation == null || !Objects.equals(key, requestedKey)) {
            key = requestedKey;
            computation = computationFactory.get();
            environment = environmentFactory.get();
            cachedResult = null;
            PreviewDebugCounters.CACHE_MISSES.incrementAndGet();
            PreviewDebugCounters.CHAIN_SIMULATIONS.incrementAndGet();
        } else if (computation.complete()) {
            PreviewDebugCounters.CACHE_HITS.incrementAndGet();
        }
        if (!computation.complete()) {
            computation.advance(environment, eventsPerSlice);
            cachedResult = computation.result();
        }
        return cachedResult;
    }

    boolean matches(Object requestedKey) {
        return computation != null && Objects.equals(key, requestedKey);
    }

    void clear() {
        key = null;
        computation = null;
        environment = null;
        cachedResult = null;
    }
}
