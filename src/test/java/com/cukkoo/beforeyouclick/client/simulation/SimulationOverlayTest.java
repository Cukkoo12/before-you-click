package com.cukkoo.beforeyouclick.client.simulation;

import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class SimulationOverlayTest {
    @Test
    void restoresNestedScopes() {
        BlockPos outer = new BlockPos(1, 2, 3);
        BlockPos inner = outer.up();

        assertFalse(SimulationOverlay.isRemoved(outer));
        SimulationOverlay.withRemoved(Set.of(outer), () -> {
            assertTrue(SimulationOverlay.isRemoved(outer));
            SimulationOverlay.withRemoved(Set.of(inner), () -> {
                assertFalse(SimulationOverlay.isRemoved(outer));
                assertTrue(SimulationOverlay.isRemoved(inner));
                return null;
            });
            assertTrue(SimulationOverlay.isRemoved(outer));
            assertFalse(SimulationOverlay.isRemoved(inner));
            return null;
        });
        assertFalse(SimulationOverlay.isRemoved(outer));
    }

    @Test
    void clearsTheFastPathAfterAnException() {
        BlockPos removed = new BlockPos(4, 5, 6);

        assertThrows(IllegalStateException.class, () ->
                SimulationOverlay.withRemoved(Set.of(removed), () -> {
                    assertTrue(SimulationOverlay.isRemoved(removed));
                    throw new IllegalStateException("expected");
                })
        );
        assertFalse(SimulationOverlay.isRemoved(removed));
    }
}
