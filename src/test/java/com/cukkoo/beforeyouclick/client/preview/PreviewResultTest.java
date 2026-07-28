package com.cukkoo.beforeyouclick.client.preview;

import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class PreviewResultTest {
    @Test
    void keepsHighestPriorityCategoryAndEnforcesTheCellLimit() {
        BlockPos first = new BlockPos(1, 2, 3);
        BlockPos second = first.east();
        PreviewResult.Builder builder = PreviewResult.builder(PreviewMode.BREAK, 1);

        assertTrue(builder.add(first, PreviewCategory.CHAIN, null));
        assertTrue(builder.add(first, PreviewCategory.TARGET, null));
        assertFalse(builder.add(second, PreviewCategory.DIRECT, null));

        PreviewResult result = builder.build();
        assertTrue(result.limited());
        assertEquals(1, result.cells().size());
        assertEquals(first, result.cells().getFirst().pos());
        assertEquals(PreviewCategory.TARGET, result.cells().getFirst().category());
    }

    @Test
    void liquidHorizontalRangeDoesNotConsumeVerticalDropDistance() {
        BlockPos source = new BlockPos(0, 64, 0);

        assertTrue(LiquidOutcomeProvider.withinHorizontal(
                source,
                new BlockPos(10, -64, 9),
                14
        ));
        assertFalse(LiquidOutcomeProvider.withinHorizontal(
                source,
                new BlockPos(15, 64, 0),
                14
        ));
    }

    @Test
    void supportedUseActionsRespectMainHandThenOffHandOrder() {
        assertEquals(
                PreviewActionResolver.Action.LIQUID,
                PreviewActionResolver.selectHeldAction(true, false, false, true, false)
        );
        assertEquals(
                PreviewActionResolver.Action.EXPLOSION,
                PreviewActionResolver.selectHeldAction(false, true, true, false, false)
        );
        assertEquals(
                PreviewActionResolver.Action.EXPLOSION,
                PreviewActionResolver.selectHeldAction(false, false, false, true, false)
        );
        assertEquals(
                PreviewActionResolver.Action.BREAK,
                PreviewActionResolver.selectHeldAction(false, true, true, false, true)
        );
    }

    @Test
    void entityBucketsAreRecognizedAsWaterPlacementActions() {
        assertTrue(PreviewActionResolver.bucketFlags(false, false, true));
        assertFalse(PreviewActionResolver.bucketFlags(false, false, false));
    }

    @Test
    void overlappingExplosionWavesUpgradeCertaintyAndCapIntensity() {
        BlockPos pos = BlockPos.ORIGIN;
        PreviewResult.Builder builder = PreviewResult.builder(PreviewMode.EXPLOSION, 4);
        builder.addExplosion(pos, PreviewCategory.EXPLOSION_POSSIBLE, null,
                new ExplosionCellData(3, 3, false));
        builder.addExplosion(pos, PreviewCategory.EXPLOSION_DEFINITE, null,
                new ExplosionCellData(2, 3, true));
        PreviewCell cell = builder.build().cells().getFirst();
        assertEquals(PreviewCategory.EXPLOSION_DEFINITE, cell.category());
        assertEquals(2, cell.explosionData().firstWave());
        assertEquals(4, cell.explosionData().hitCount());
    }

    @Test
    void possibleLiquidCellsAreNotIncludedInDefiniteHudCount() {
        PreviewResult.Builder builder = PreviewResult.builder(PreviewMode.LIQUID, 8);
        builder.add(BlockPos.ORIGIN, PreviewCategory.LIQUID_FLOW, null);
        builder.add(BlockPos.ORIGIN.east(), PreviewCategory.LIQUID_POSSIBLE, null);
        PreviewResult result = builder.build();
        assertEquals(1, result.count(PreviewCategory.LIQUID_FLOW));
        assertEquals(1, result.count(PreviewCategory.LIQUID_POSSIBLE));
    }
}
