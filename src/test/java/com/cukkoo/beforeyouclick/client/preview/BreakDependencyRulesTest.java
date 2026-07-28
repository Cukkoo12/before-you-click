package com.cukkoo.beforeyouclick.client.preview;

import net.minecraft.block.enums.RailShape;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

final class BreakDependencyRulesTest {
    @Test
    void ascendingRailsTrackTheirRaisedSideSupport() {
        assertEquals(Direction.EAST,
                BreakDependencyRules.ascendingSupportDirection(RailShape.ASCENDING_EAST));
        assertEquals(Direction.NORTH,
                BreakDependencyRules.ascendingSupportDirection(RailShape.ASCENDING_NORTH));
        assertNull(BreakDependencyRules.ascendingSupportDirection(RailShape.EAST_WEST));
    }

    @Test
    void horizontalScaffoldingSupportStopsAtVanillasSevenBlockLimit() {
        Set<BlockPos> cluster = new LinkedHashSet<>();
        for (int x = 0; x <= 7; x++) cluster.add(new BlockPos(x, 64, 0));

        Set<BlockPos> unstable = BreakDependencyRules.unstableScaffolding(
                cluster, pos -> pos.equals(new BlockPos(0, 64, 0)));

        assertFalse(unstable.contains(new BlockPos(6, 64, 0)));
        assertTrue(unstable.contains(new BlockPos(7, 64, 0)));
    }
}
