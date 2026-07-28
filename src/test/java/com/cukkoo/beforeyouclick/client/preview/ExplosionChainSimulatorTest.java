package com.cukkoo.beforeyouclick.client.preview;

import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;

import static org.junit.jupiter.api.Assertions.*;

final class ExplosionChainSimulatorTest {
    @Test
    void singleTntHasNoChain() {
        var initial = explosive("a", 0, ExplosionChainSimulator.Type.TNT_BLOCK);
        var result = simulate(initial, List.of(initial), Map.of());
        assertEquals(1, result.events().size());
        assertEquals(1, result.waves());
    }

    @Test
    void adjacentTntCreatesWaveTwoAndMovingAreaIsPossible() {
        var first = explosive("a", 0, ExplosionChainSimulator.Type.TNT_BLOCK);
        var second = explosive("b", 1, ExplosionChainSimulator.Type.TNT_BLOCK);
        Map<String, ExplosionRayMarcher.Result> rays = Map.of(
                "a", ray(Set.of(pos(1)), Set.of()),
                "b", ray(Set.of(pos(5)), Set.of())
        );
        var result = simulate(first, List.of(first, second), rays);
        assertEquals(List.of(1, 2), result.events().stream().map(ExplosionChainSimulator.Event::wave).toList());
        assertTrue(result.events().get(1).estimatedCenter());
        assertFalse(result.impacts().get(pos(5)).definite());
    }

    @Test
    void tntCrystalTntProducesThreeWaves() {
        var tntA = explosive("a", 0, ExplosionChainSimulator.Type.TNT_BLOCK);
        var crystal = explosive("c", 1, ExplosionChainSimulator.Type.END_CRYSTAL);
        var tntB = explosive("b", 2, ExplosionChainSimulator.Type.TNT_BLOCK);
        var result = simulate(tntA, List.of(tntA, crystal, tntB), Map.of(
                "a", ray(Set.of(pos(1)), Set.of()),
                "c", ray(Set.of(pos(2)), Set.of())
        ));
        assertEquals(3, result.events().size());
        assertEquals(3, result.waves());
    }

    @Test
    void oneCrystalCanTriggerTwoExplosives() {
        var crystal = explosive("c", 0, ExplosionChainSimulator.Type.END_CRYSTAL);
        var left = explosive("l", -1, ExplosionChainSimulator.Type.TNT_BLOCK);
        var right = explosive("r", 1, ExplosionChainSimulator.Type.END_CRYSTAL);
        var result = simulate(crystal, List.of(crystal, left, right), Map.of(
                "c", ray(Set.of(pos(-1), pos(1)), Set.of())
        ));
        assertEquals(3, result.events().size());
        assertEquals(2, result.events().stream().filter(event -> event.wave() == 2).count());
    }

    @Test
    void sameTntReachedByTwoExplosionsIsQueuedOnlyOnce() {
        var initial = explosive("i", 0, ExplosionChainSimulator.Type.END_CRYSTAL);
        var left = explosive("l", 1, ExplosionChainSimulator.Type.END_CRYSTAL);
        var right = explosive("r", 2, ExplosionChainSimulator.Type.END_CRYSTAL);
        var tnt = explosive("t", 3, ExplosionChainSimulator.Type.TNT_BLOCK);
        var result = simulate(initial, List.of(initial, left, right, tnt), Map.of(
                "i", ray(Set.of(pos(1), pos(2)), Set.of()),
                "l", ray(Set.of(pos(3)), Set.of()),
                "r", ray(Set.of(pos(3)), Set.of())
        ));
        assertEquals(1, result.events().stream()
                .filter(event -> event.explosive().id().equals("t")).count());
    }

    @Test
    void definiteBarrierRemovalExpandsTheNextWave() {
        BlockPos barrier = pos(4);
        BlockPos exposed = pos(8);
        var initial = explosive("i", 0, ExplosionChainSimulator.Type.END_CRYSTAL);
        var crystal = explosive("c", 1, ExplosionChainSimulator.Type.END_CRYSTAL);
        GraphEnvironment environment = new GraphEnvironment(List.of(initial, crystal), Map.of());
        environment.dynamic = (explosive, removed) -> {
            if (explosive.id().equals("i")) return ray(Set.of(pos(1), barrier), Set.of());
            return removed.contains(barrier)
                    ? ray(Set.of(exposed), Set.of())
                    : ray(Set.of(), Set.of());
        };
        var result = ExplosionChainSimulator.simulate(initial, environment, 64, 8);
        assertTrue(result.impacts().containsKey(exposed));
        assertTrue(result.impacts().get(exposed).definite());
    }

    @Test
    void tntBehindUncertainWaterEnvelopeIsOnlyPossible() {
        var initial = explosive("i", 0, ExplosionChainSimulator.Type.END_CRYSTAL);
        var tnt = explosive("t", 4, ExplosionChainSimulator.Type.TNT_BLOCK);
        var result = simulate(initial, List.of(initial, tnt), Map.of(
                "i", ray(Set.of(), Set.of(pos(4)))
        ));
        assertEquals(ExplosionChainSimulator.Certainty.POSSIBLE,
                result.events().get(1).certainty());
    }

    @Test
    void eventAndWaveLimitsProducePartialEstimate() {
        List<ExplosionChainSimulator.Explosive> fan = new ArrayList<>();
        var initial = explosive("i", 0, ExplosionChainSimulator.Type.END_CRYSTAL);
        fan.add(initial);
        Set<BlockPos> all = new java.util.LinkedHashSet<>();
        for (int x = 1; x <= 70; x++) {
            fan.add(explosive("e" + x, x, ExplosionChainSimulator.Type.END_CRYSTAL));
            all.add(pos(x));
        }
        var eventLimited = ExplosionChainSimulator.simulate(
                initial, new GraphEnvironment(fan, Map.of("i", ray(all, Set.of()))), 64, 8);
        assertTrue(eventLimited.partial());
        assertEquals(64, eventLimited.events().size());
        assertEquals(ExplosionLimitReason.EVENT_LIMIT, eventLimited.limitReason());

        List<ExplosionChainSimulator.Explosive> line = new ArrayList<>();
        Map<String, ExplosionRayMarcher.Result> rays = new HashMap<>();
        for (int x = 0; x < 10; x++) {
            line.add(explosive("l" + x, x, ExplosionChainSimulator.Type.END_CRYSTAL));
            if (x < 9) rays.put("l" + x, ray(Set.of(pos(x + 1)), Set.of()));
        }
        var waveLimited = ExplosionChainSimulator.simulate(
                line.getFirst(), new GraphEnvironment(line, rays), 64, 8);
        assertTrue(waveLimited.partial());
        assertEquals(8, waveLimited.waves());
        assertEquals(ExplosionLimitReason.WAVE_LIMIT, waveLimited.limitReason());
    }

    @Test
    void tenAdjacentTntAreAllFoundInBoundedWaves() {
        List<ExplosionChainSimulator.Explosive> tnt = new ArrayList<>();
        Map<String, ExplosionRayMarcher.Result> rays = new HashMap<>();
        for (int x = 0; x < 10; x++) {
            tnt.add(explosive("t" + x, x, ExplosionChainSimulator.Type.TNT_BLOCK));
            Set<BlockPos> reached = new java.util.LinkedHashSet<>();
            for (int other = 0; other < 10; other++) {
                if (other != x && Math.abs(other - x) <= 4) reached.add(pos(other));
            }
            rays.put("t" + x, ray(reached, Set.of()));
        }
        var result = simulate(tnt.getFirst(), tnt, rays);
        assertEquals(10, result.events().size());
        assertEquals(4, result.waves());
        assertEquals(ExplosionChainSimulator.Certainty.DEFINITE, result.events().getFirst().certainty());
        assertTrue(result.events().stream().skip(1)
                .allMatch(event -> event.certainty() == ExplosionChainSimulator.Certainty.POSSIBLE));
        assertFalse(result.partial());
    }

    @Test
    void spacedAndZigzagTntContinueThroughPossibleParents() {
        List<ExplosionChainSimulator.Explosive> explosives = List.of(
                explosiveAt("a", 0, 0), explosiveAt("b", 3, 0),
                explosiveAt("c", 3, 3), explosiveAt("d", 6, 3));
        Map<String, ExplosionRayMarcher.Result> rays = Map.of(
                "a", ray(Set.of(new BlockPos(3, 0, 0)), Set.of()),
                "b", ray(Set.of(new BlockPos(3, 0, 3)), Set.of()),
                "c", ray(Set.of(new BlockPos(6, 0, 3)), Set.of())
        );
        var result = simulate(explosives.getFirst(), explosives, rays);
        assertEquals(4, result.events().size());
        assertEquals(ExplosionChainSimulator.Certainty.POSSIBLE,
                result.events().getLast().certainty());
    }

    @Test
    void fourByFourClusterQueuesEveryTntOnlyOnce() {
        List<ExplosionChainSimulator.Explosive> explosives = new ArrayList<>();
        Set<BlockPos> all = new java.util.LinkedHashSet<>();
        for (int x = 0; x < 4; x++) for (int z = 0; z < 4; z++) {
            explosives.add(explosiveAt("t" + x + "_" + z, x, z));
            all.add(new BlockPos(x, 0, z));
        }
        Map<String, ExplosionRayMarcher.Result> rays = new HashMap<>();
        for (var explosive : explosives) rays.put(explosive.id(), ray(all, Set.of()));
        var result = simulate(explosives.getFirst(), explosives, rays);
        assertEquals(16, result.events().size());
        assertEquals(16, result.events().stream()
                .map(event -> event.explosive().id()).distinct().count());
    }

    @Test
    void incrementalSlicesRetainProgressUntilTheChainCompletes() {
        List<ExplosionChainSimulator.Explosive> explosives = new ArrayList<>();
        Set<BlockPos> all = new java.util.LinkedHashSet<>();
        for (int x = 0; x < 30; x++) {
            explosives.add(explosive("s" + x, x, ExplosionChainSimulator.Type.END_CRYSTAL));
            all.add(pos(x));
        }
        GraphEnvironment environment = new GraphEnvironment(
                explosives, Map.of("s0", ray(all, Set.of())));
        var computation = ExplosionChainSimulator.start(explosives.getFirst(), 64, 8);
        int slices = 0;
        int previousEvents = 0;
        while (!computation.complete()) {
            assertTrue(computation.advance(environment, 2) <= 2);
            int currentEvents = computation.result().events().size();
            assertTrue(currentEvents >= previousEvents);
            previousEvents = currentEvents;
            slices++;
        }
        var result = computation.result();
        assertEquals(30, result.events().size());
        assertFalse(result.partial());
        assertTrue(slices >= 15);
    }

    private static ExplosionChainSimulator.Result simulate(
            ExplosionChainSimulator.Explosive initial,
            List<ExplosionChainSimulator.Explosive> explosives,
            Map<String, ExplosionRayMarcher.Result> rays) {
        return ExplosionChainSimulator.simulate(initial,
                new GraphEnvironment(explosives, rays), 64, 8);
    }

    private static ExplosionChainSimulator.Explosive explosive(
            String id, int x, ExplosionChainSimulator.Type type) {
        return new ExplosionChainSimulator.Explosive(
                id, new Vec3d(x + 0.5, 0.5, 0.5), 4.0f, type,
                Set.of(pos(x)), type == ExplosionChainSimulator.Type.TNT_BLOCK);
    }

    private static ExplosionChainSimulator.Explosive explosiveAt(String id, int x, int z) {
        BlockPos pos = new BlockPos(x, 0, z);
        return new ExplosionChainSimulator.Explosive(
                id, Vec3d.ofCenter(pos), 4.0f, ExplosionChainSimulator.Type.TNT_BLOCK,
                Set.of(pos), true);
    }

    private static BlockPos pos(int x) { return new BlockPos(x, 0, 0); }

    private static ExplosionRayMarcher.Result ray(Set<BlockPos> definite, Set<BlockPos> possible) {
        return new ExplosionRayMarcher.Result(definite, possible);
    }

    private static final class GraphEnvironment implements ExplosionChainSimulator.Environment {
        private final List<ExplosionChainSimulator.Explosive> explosives;
        private final Map<String, ExplosionRayMarcher.Result> rays;
        private BiFunction<ExplosionChainSimulator.Explosive, Set<BlockPos>,
                ExplosionRayMarcher.Result> dynamic;

        private GraphEnvironment(List<ExplosionChainSimulator.Explosive> explosives,
                                 Map<String, ExplosionRayMarcher.Result> rays) {
            this.explosives = explosives;
            this.rays = rays;
        }

        public ExplosionRayMarcher.Result trace(
                ExplosionChainSimulator.Explosive explosive, Set<BlockPos> removed) {
            return dynamic != null ? dynamic.apply(explosive, removed)
                    : rays.getOrDefault(explosive.id(), ray(Set.of(), Set.of()));
        }

        public Collection<ExplosionChainSimulator.Explosive> explosivesIn(Set<BlockPos> affected) {
            return explosives.stream()
                    .filter(explosive -> explosive.triggerCells().stream().anyMatch(affected::contains))
                    .toList();
        }
    }
}
