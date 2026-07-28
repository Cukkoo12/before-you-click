package com.cukkoo.beforeyouclick.client.render;

import com.cukkoo.beforeyouclick.client.preview.ExplosionCellData;
import com.cukkoo.beforeyouclick.client.preview.ExplosionData;
import com.cukkoo.beforeyouclick.client.preview.ExplosionLimitReason;
import com.cukkoo.beforeyouclick.client.preview.ExplosionWaveData;
import com.cukkoo.beforeyouclick.client.preview.PreviewCategory;
import com.cukkoo.beforeyouclick.client.preview.PreviewMode;
import com.cukkoo.beforeyouclick.client.preview.PreviewResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

final class ExplosionRenderSnapshotTest {
    @Test
    void completedChainUsesOneRevisionForWavesAndNonEmptyBlockGeometry() {
        PreviewResult result = explosionResult(7L, 6, 4, 10);
        ExplosionRenderSnapshot snapshot = ExplosionRenderSnapshot.from(result);
        assertEquals(7L, snapshot.revision());
        assertEquals(10, snapshot.affectedBlocks());
        assertEquals(10, snapshot.waveEvents());
    }

    @Test
    void mismatchedWaveAndBlockRevisionsAreRejected() {
        PreviewResult.Builder builder = PreviewResult.builder(PreviewMode.EXPLOSION, 4)
                .revision(2L);
        builder.explosion(data(1L, 1));
        assertThrows(IllegalStateException.class,
                () -> ExplosionRenderSnapshot.from(builder.build()));
    }

    @Test
    void singleAndTwoTntSnapshotsRetainAffectedBlockGeometry() {
        assertTrue(ExplosionRenderSnapshot.from(explosionResult(1L, 1, 1, 1))
                .affectedBlocks() > 0);
        assertTrue(ExplosionRenderSnapshot.from(explosionResult(2L, 2, 2, 2))
                .affectedBlocks() > 0);
    }

    private static PreviewResult explosionResult(
            long revision, int definite, int possible, int events) {
        PreviewResult.Builder builder = PreviewResult.builder(
                PreviewMode.EXPLOSION, definite + possible + 2).revision(revision);
        for (int index = 0; index < definite; index++) {
            builder.addExplosion(new BlockPos(index, 64, 0),
                    PreviewCategory.EXPLOSION_DEFINITE, null,
                    new ExplosionCellData(1, 1, true));
        }
        for (int index = 0; index < possible; index++) {
            builder.addExplosion(new BlockPos(index, 64, 1),
                    PreviewCategory.EXPLOSION_POSSIBLE, null,
                    new ExplosionCellData(2, 1, false));
        }
        builder.explosion(data(revision, events));
        return builder.build();
    }

    private static ExplosionData data(long revision, int events) {
        List<ExplosionWaveData> waves = java.util.stream.IntStream.range(0, events)
                .mapToObj(index -> new ExplosionWaveData(
                        new Vec3d(index, 64, 0), 8.0f, index + 1,
                        index > 0, index > 0))
                .toList();
        return new ExplosionData(
                Vec3d.ZERO, 8.0f, "source", "risk", waves,
                events, false, ExplosionLimitReason.NONE,
                false, 0, revision);
    }
}
