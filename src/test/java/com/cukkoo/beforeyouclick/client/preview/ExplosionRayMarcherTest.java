package com.cukkoo.beforeyouclick.client.preview;

import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class ExplosionRayMarcherTest {
    @Test
    void lowerAndUpperVanillaEnergyBoundsProduceDefiniteAndPossibleSets() {
        ExplosionRayMarcher.Result result = ExplosionRayMarcher.trace(
                new ExplosionRayMarcher.Environment() {
                    public boolean inBounds(BlockPos pos) {
                        return Math.abs(pos.getX()) < 20 && Math.abs(pos.getY()) < 20 && Math.abs(pos.getZ()) < 20;
                    }
                    public float resistance(BlockPos pos) { return -1.0f; }
                    public boolean isTarget(BlockPos pos) { return true; }
                },
                new Vec3d(0.5, 0.5, 0.5), 4.0f
        );
        assertTrue(result.definite().contains(BlockPos.ORIGIN));
        assertFalse(result.possible().isEmpty());
        assertTrue(result.definite().stream().noneMatch(result.possible()::contains));
    }

    @Test
    void recordsReachedAirCellsForEntityChainTriggersWithoutCountingThemAsBlocks() {
        ExplosionRayMarcher.Result result = ExplosionRayMarcher.trace(
                new ExplosionRayMarcher.Environment() {
                    public boolean inBounds(BlockPos pos) { return pos.getSquaredDistance(BlockPos.ORIGIN) < 100; }
                    public float resistance(BlockPos pos) { return -1.0f; }
                    public boolean isTarget(BlockPos pos) { return false; }
                },
                new Vec3d(0.5, 0.5, 0.5), 4.0f
        );
        assertTrue(result.definite().isEmpty());
        assertTrue(result.reachedDefinite().contains(BlockPos.ORIGIN));
    }
}
