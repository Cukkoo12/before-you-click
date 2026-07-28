package com.cukkoo.beforeyouclick.client.simulation;

import net.minecraft.util.math.BlockPos;

import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

public final class SimulationOverlay {
    private static final ThreadLocal<Set<BlockPos>> REMOVED = new ThreadLocal<>();
    private static final AtomicInteger ACTIVE_SCOPES = new AtomicInteger();

    private SimulationOverlay() {
    }

    public static boolean isRemoved(BlockPos pos) {
        // World#getBlockState is one of the hottest client methods. Avoid a ThreadLocal
        // lookup for the overwhelmingly common case where no simulation is running.
        if (ACTIVE_SCOPES.get() == 0) {
            return false;
        }
        Set<BlockPos> removed = REMOVED.get();
        return removed != null && removed.contains(pos);
    }

    public static <T> T withRemoved(Set<BlockPos> removed, Supplier<T> operation) {
        Set<BlockPos> previous = REMOVED.get();
        REMOVED.set(removed);
        ACTIVE_SCOPES.incrementAndGet();
        try {
            return operation.get();
        } finally {
            ACTIVE_SCOPES.decrementAndGet();
            if (previous == null) {
                REMOVED.remove();
            } else {
                REMOVED.set(previous);
            }
        }
    }
}
