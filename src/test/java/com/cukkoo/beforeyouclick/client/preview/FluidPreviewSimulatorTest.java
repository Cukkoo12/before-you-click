package com.cukkoo.beforeyouclick.client.preview;

import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class FluidPreviewSimulatorTest {
    @Test
    void flatWaterFootprintMatchesLevelSevenDiamond() {
        var result = FluidPreviewSimulator.simulate(flatFloor(), new BlockPos(0, 1, 0),
                FluidPreviewSimulator.Kind.WATER, 256, 16, 16, 4096);
        java.util.Set<BlockPos> vanillaReference = new java.util.HashSet<>();
        for (int x = -7; x <= 7; x++) for (int z = -7; z <= 7; z++) {
            if (Math.abs(x) + Math.abs(z) <= 7) vanillaReference.add(new BlockPos(x, 1, z));
        }
        assertEquals(vanillaReference, result.cells().keySet());
        assertTrue(result.cells().values().stream().allMatch(FluidPreviewSimulator.Cell::definite));
        assertFalse(result.limited());
    }

    @Test
    void spreadChoosesTheShortestSlopeTowardADrop() {
        FluidPreviewSimulator.Environment environment = new TestEnvironment() {
            @Override public boolean canOccupy(BlockPos pos, FluidPreviewSimulator.Kind kind) {
                return pos.getY() >= 1 || pos.equals(new BlockPos(2, 0, 0));
            }
        };
        var result = FluidPreviewSimulator.simulate(environment, new BlockPos(0, 1, 0),
                FluidPreviewSimulator.Kind.WATER, 64, 8, 8, 1024);
        assertTrue(result.cells().containsKey(new BlockPos(1, 1, 0)));
        assertFalse(result.cells().containsKey(new BlockPos(0, 1, 1)));
        assertTrue(result.cells().get(new BlockPos(2, 0, 0)).falling());
    }

    @Test
    void waterTurnsStillLavaIntoObsidian() {
        FluidPreviewSimulator.Environment environment = new TestEnvironment() {
            @Override public FluidPreviewSimulator.ExistingFluid existingFluid(BlockPos pos) {
                return pos.equals(new BlockPos(1, 1, 0))
                        ? new FluidPreviewSimulator.ExistingFluid(
                        FluidPreviewSimulator.Kind.LAVA, 8, true)
                        : FluidPreviewSimulator.ExistingFluid.EMPTY;
            }
        };
        var result = FluidPreviewSimulator.simulate(environment, new BlockPos(0, 1, 0),
                FluidPreviewSimulator.Kind.WATER, 64, 8, 8, 1024);
        assertEquals(FluidPreviewSimulator.Reaction.OBSIDIAN,
                result.reactions().get(new BlockPos(1, 1, 0)).reaction());
        assertTrue(result.reactions().get(new BlockPos(1, 1, 0)).definite());
    }

    @Test
    void equalSlopeBranchesArePossibleButSingleNearestDropIsDefinite() {
        FluidPreviewSimulator.Environment equalDrops = new TestEnvironment() {
            @Override public boolean canOccupy(BlockPos pos, FluidPreviewSimulator.Kind kind) {
                return pos.getY() >= 1
                        || pos.equals(new BlockPos(2, 0, 0))
                        || pos.equals(new BlockPos(-2, 0, 0));
            }
        };
        var ambiguous = FluidPreviewSimulator.simulate(equalDrops, new BlockPos(0, 1, 0),
                FluidPreviewSimulator.Kind.WATER, 64, 8, 8, 1024);
        assertFalse(ambiguous.cells().get(new BlockPos(1, 1, 0)).definite());
        assertFalse(ambiguous.cells().get(new BlockPos(-1, 1, 0)).definite());

        FluidPreviewSimulator.Environment nearAndFar = new TestEnvironment() {
            @Override public boolean canOccupy(BlockPos pos, FluidPreviewSimulator.Kind kind) {
                return pos.getY() >= 1
                        || pos.equals(new BlockPos(2, 0, 0))
                        || pos.equals(new BlockPos(-4, 0, 0));
            }
        };
        var certain = FluidPreviewSimulator.simulate(nearAndFar, new BlockPos(0, 1, 0),
                FluidPreviewSimulator.Kind.WATER, 64, 8, 8, 1024);
        assertTrue(certain.cells().get(new BlockPos(1, 1, 0)).definite());
        assertFalse(certain.cells().containsKey(new BlockPos(-1, 1, 0)));
    }

    @Test
    void narrowCorridorDoesNotLeakThroughBlockedSideExit() {
        FluidPreviewSimulator.Environment corridor = new TestEnvironment() {
            @Override public boolean canOccupy(BlockPos pos, FluidPreviewSimulator.Kind kind) {
                return pos.getY() == 1 && pos.getZ() == 0 && pos.getX() >= 0;
            }
        };
        var result = FluidPreviewSimulator.simulate(corridor, new BlockPos(0, 1, 0),
                FluidPreviewSimulator.Kind.WATER, 64, 8, 8, 1024);
        assertTrue(result.cells().containsKey(new BlockPos(4, 1, 0)));
        assertFalse(result.cells().containsKey(new BlockPos(1, 1, 1)));
    }

    @Test
    void waterAndLavaUseDifferentFlatGroundLevelDecay() {
        var water = FluidPreviewSimulator.simulate(flatFloor(), new BlockPos(0, 1, 0),
                FluidPreviewSimulator.Kind.WATER, 256, 16, 16, 4096);
        var lava = FluidPreviewSimulator.simulate(flatFloor(), new BlockPos(0, 1, 0),
                FluidPreviewSimulator.Kind.LAVA, 256, 16, 16, 4096);
        assertEquals(113, water.cells().size());
        assertEquals(25, lava.cells().size());
    }

    @Test
    void reactionReachedOnlyThroughAmbiguousBranchStaysPossible() {
        FluidPreviewSimulator.Environment environment = new TestEnvironment() {
            @Override public boolean canOccupy(BlockPos pos, FluidPreviewSimulator.Kind kind) {
                return (pos.getY() == 1 && pos.getZ() == 0
                        && pos.getX() >= -2 && pos.getX() <= 1)
                        || pos.equals(new BlockPos(2, 0, 0))
                        || pos.equals(new BlockPos(-2, 0, 0));
            }
            @Override public FluidPreviewSimulator.ExistingFluid existingFluid(BlockPos pos) {
                return pos.equals(new BlockPos(2, 1, 0))
                        ? new FluidPreviewSimulator.ExistingFluid(
                        FluidPreviewSimulator.Kind.LAVA, 8, true)
                        : FluidPreviewSimulator.ExistingFluid.EMPTY;
            }
        };
        var result = FluidPreviewSimulator.simulate(environment, new BlockPos(0, 1, 0),
                FluidPreviewSimulator.Kind.WATER, 64, 8, 8, 1024);
        assertFalse(result.reactions().get(new BlockPos(2, 1, 0)).definite());
    }

    private static FluidPreviewSimulator.Environment flatFloor() {
        return new TestEnvironment() {};
    }

    private static class TestEnvironment implements FluidPreviewSimulator.Environment {
        public boolean isInBuildLimit(BlockPos pos) { return pos.getY() >= -64 && pos.getY() < 320; }
        public boolean canOccupy(BlockPos pos, FluidPreviewSimulator.Kind kind) { return pos.getY() >= 1; }
        public boolean receivesFlow(BlockPos from, BlockPos to, Direction direction) { return true; }
        public FluidPreviewSimulator.ExistingFluid existingFluid(BlockPos pos) {
            return FluidPreviewSimulator.ExistingFluid.EMPTY;
        }
        public boolean ultrawarm() { return false; }
    }
}
