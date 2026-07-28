package com.cukkoo.beforeyouclick.client.preview;

import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

final class ExplosionChainSessionTest {
    @BeforeEach
    void resetCounters() {
        PreviewDebugCounters.reset();
    }

    @Test
    void providerStyleSessionCompletesTenTntAcrossFramesThenUsesCache() {
        Harness harness = new Harness(10);
        ExplosionChainSession session = new ExplosionChainSession();
        SnapshotRevisionTracker revisions = new SnapshotRevisionTracker();

        ExplosionChainSimulator.Result firstFrame = session.update(
                "same-target-item-world",
                () -> ExplosionChainSimulator.start(harness.initial(), 64, 8),
                () -> harness,
                2
        );
        assertFalse(firstFrame.complete());
        assertTrue(firstFrame.events().size() <= 2);
        assertEquals(1L, revisions.update(firstFrame));

        ExplosionChainSimulator.Result result = firstFrame;
        int frames = 1;
        long previousRevision = revisions.revision();
        while (!result.complete()) {
            result = session.update(
                    "same-target-item-world",
                    () -> ExplosionChainSimulator.start(harness.initial(), 64, 8),
                    () -> harness,
                    2
            );
            long currentRevision = revisions.update(result);
            assertTrue(currentRevision > previousRevision);
            previousRevision = currentRevision;
            frames++;
        }
        assertEquals(10, result.events().size());
        assertEquals(4, result.waves());
        assertFalse(result.partial());
        assertEquals(6, frames);
        assertEquals(10, harness.rayCalls.get());

        for (int frame = 0; frame < 100; frame++) {
            // Camera movement is intentionally absent from the key.
            var cached = session.update(
                    "same-target-item-world",
                    () -> ExplosionChainSimulator.start(harness.initial(), 64, 8),
                    () -> harness,
                    2
            );
            assertSame(result, cached);
            assertEquals(previousRevision, revisions.update(cached));
        }
        assertEquals(10, harness.rayCalls.get());
        assertEquals(100, PreviewDebugCounters.CACHE_HITS.get());
    }

    @Test
    void targetChangeAndAltStyleClearDiscardOldIncrementalProgress() {
        Harness harness = new Harness(10);
        ExplosionChainSession session = new ExplosionChainSession();
        var old = session.update("target-a",
                () -> ExplosionChainSimulator.start(harness.initial(), 64, 8),
                () -> harness, 2);
        assertFalse(old.complete());

        var changed = session.update("target-b",
                () -> ExplosionChainSimulator.start(harness.initial(), 64, 8),
                () -> harness, 2);
        assertFalse(changed.complete());
        assertEquals(old.events().size(), changed.events().size());
        assertEquals(2, PreviewDebugCounters.CHAIN_SIMULATIONS.get());

        session.clear();
        SnapshotRevisionTracker revisions = new SnapshotRevisionTracker();
        revisions.update(changed);
        revisions.clear();
        assertEquals(0L, revisions.revision());
        assertFalse(session.matches("target-b"));
        session.update("target-b",
                () -> ExplosionChainSimulator.start(harness.initial(), 64, 8),
                () -> harness, 2);
        assertEquals(3, PreviewDebugCounters.CHAIN_SIMULATIONS.get());
    }

    private static final class Harness implements ExplosionChainSimulator.Environment {
        private final List<ExplosionChainSimulator.Explosive> explosives = new ArrayList<>();
        private final AtomicInteger rayCalls = new AtomicInteger();

        private Harness(int count) {
            for (int x = 0; x < count; x++) {
                BlockPos pos = new BlockPos(x, 64, 0);
                explosives.add(new ExplosionChainSimulator.Explosive(
                        "tnt:" + x,
                        new Vec3d(x + 0.5, 64, 0.5),
                        4.0f,
                        ExplosionChainSimulator.Type.TNT_BLOCK,
                        Set.of(pos),
                        true
                ));
            }
        }

        private ExplosionChainSimulator.Explosive initial() {
            return explosives.getFirst();
        }

        public ExplosionRayMarcher.Result trace(
                ExplosionChainSimulator.Explosive explosive,
                Set<BlockPos> definitelyRemoved
        ) {
            rayCalls.incrementAndGet();
            int x = BlockPos.ofFloored(explosive.center()).getX();
            Set<BlockPos> reached = new LinkedHashSet<>();
            for (int other = 0; other < explosives.size(); other++) {
                if (other != x && Math.abs(other - x) <= 4) {
                    reached.add(new BlockPos(other, 64, 0));
                }
            }
            return new ExplosionRayMarcher.Result(reached, Set.of());
        }

        public Collection<ExplosionChainSimulator.Explosive> explosivesIn(Set<BlockPos> affected) {
            return explosives.stream()
                    .filter(explosive -> affected.contains(explosive.triggerCells().iterator().next()))
                    .toList();
        }
    }
}
