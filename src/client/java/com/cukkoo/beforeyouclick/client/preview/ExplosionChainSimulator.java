package com.cukkoo.beforeyouclick.client.preview;

import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Resumable, bounded, wave-by-wave explosion propagation. */
final class ExplosionChainSimulator {
    private ExplosionChainSimulator() {}

    static Computation start(Explosive initial, int maxEvents, int maxWaves) {
        return new Computation(initial, Math.max(1, maxEvents), Math.max(1, maxWaves));
    }

    static Result simulate(
            Explosive initial,
            Environment environment,
            int maxEvents,
            int maxWaves
    ) {
        Computation computation = start(initial, maxEvents, maxWaves);
        while (!computation.complete()) {
            computation.advance(environment, Integer.MAX_VALUE);
        }
        return computation.result();
    }

    static final class Computation {
        private final int eventLimit;
        private final int waveLimit;
        private final List<Event> events = new ArrayList<>();
        private final Map<BlockPos, CellImpact> impacts = new LinkedHashMap<>();
        private final Map<BlockPos, CellImpact> danger = new LinkedHashMap<>();
        private final Set<BlockPos> definitelyRemoved = new LinkedHashSet<>();
        private final Set<String> processed = new HashSet<>();
        private List<Scheduled> current;
        private int currentIndex;
        private final Map<String, Scheduled> next = new LinkedHashMap<>();
        private final Set<BlockPos> removedThisWave = new LinkedHashSet<>();
        private int wave = 1;
        private boolean complete;
        private boolean partial;
        private ExplosionLimitReason limitReason = ExplosionLimitReason.NONE;

        private Computation(Explosive initial, int eventLimit, int waveLimit) {
            this.eventLimit = eventLimit;
            this.waveLimit = waveLimit;
            this.current = List.of(new Scheduled(initial, Certainty.DEFINITE));
        }

        int advance(Environment environment, int eventBudget) {
            int budget = Math.max(1, eventBudget);
            int processedThisSlice = 0;
            while (!complete && processedThisSlice < budget) {
                if (currentIndex >= current.size()) {
                    finishWave();
                    continue;
                }
                if (events.size() >= eventLimit) {
                    stopPartial(ExplosionLimitReason.EVENT_LIMIT);
                    break;
                }

                Scheduled scheduled = current.get(currentIndex++);
                Explosive explosive = scheduled.explosive();
                if (!processed.add(explosive.id())) continue;
                processEvent(environment, scheduled, explosive);
                processedThisSlice++;
            }
            return processedThisSlice;
        }

        private void processEvent(
                Environment environment,
                Scheduled scheduled,
                Explosive explosive
        ) {
            boolean estimated = explosive.movingAfterTrigger() && wave > 1;
            events.add(new Event(explosive, wave, scheduled.certainty(), estimated));

            ExplosionRayMarcher.Result raw = environment.trace(
                    explosive, Set.copyOf(definitelyRemoved));
            Set<BlockPos> definite = new LinkedHashSet<>();
            Set<BlockPos> possible = new LinkedHashSet<>(raw.possible());
            if (scheduled.certainty() == Certainty.DEFINITE && !estimated) {
                definite.addAll(raw.definite());
            } else {
                possible.addAll(raw.definite());
            }
            possible.removeAll(definite);
            mergeImpacts(impacts, definite, true);
            mergeImpacts(impacts, possible, false);
            removedThisWave.addAll(definite);

            Set<BlockPos> reachedDefinite = new LinkedHashSet<>();
            Set<BlockPos> reachedPossible = new LinkedHashSet<>(raw.reachedPossible());
            if (scheduled.certainty() == Certainty.DEFINITE && !estimated) {
                reachedDefinite.addAll(raw.reachedDefinite());
            } else {
                reachedPossible.addAll(raw.reachedDefinite());
            }
            reachedPossible.removeAll(reachedDefinite);
            mergeImpacts(danger, reachedDefinite, true);
            mergeImpacts(danger, reachedPossible, false);

            Set<BlockPos> allReached = new LinkedHashSet<>(reachedDefinite);
            allReached.addAll(reachedPossible);
            for (Explosive candidate : environment.explosivesIn(allReached)) {
                if (processed.contains(candidate.id()) || candidate.id().equals(explosive.id())) continue;
                boolean definitelyTriggered = intersects(candidate.triggerCells(), reachedDefinite)
                        && scheduled.certainty() == Certainty.DEFINITE
                        && !estimated
                        && !candidate.movingAfterTrigger();
                Scheduled proposed = new Scheduled(candidate,
                        definitelyTriggered ? Certainty.DEFINITE : Certainty.POSSIBLE);
                next.merge(candidate.id(), proposed, Scheduled::stronger);
            }
        }

        private void mergeImpacts(
                Map<BlockPos, CellImpact> destination,
                Set<BlockPos> positions,
                boolean definite
        ) {
            for (BlockPos pos : positions) {
                destination.merge(pos, new CellImpact(definite, wave, 1), CellImpact::merge);
            }
        }

        private void finishWave() {
            definitelyRemoved.addAll(removedThisWave);
            removedThisWave.clear();
            if (next.isEmpty()) {
                complete = true;
                return;
            }
            wave++;
            if (wave > waveLimit) {
                stopPartial(ExplosionLimitReason.WAVE_LIMIT);
                return;
            }
            current = new ArrayList<>(next.values());
            next.clear();
            currentIndex = 0;
        }

        private void stopPartial(ExplosionLimitReason reason) {
            partial = true;
            limitReason = reason;
            complete = true;
        }

        boolean complete() {
            return complete;
        }

        int queuedEvents() {
            return Math.max(0, current.size() - currentIndex) + next.size();
        }

        Result result() {
            int waves = events.stream().mapToInt(Event::wave).max().orElse(0);
            return new Result(
                    List.copyOf(events),
                    Map.copyOf(impacts),
                    Map.copyOf(danger),
                    Set.copyOf(definitelyRemoved),
                    partial,
                    waves,
                    limitReason,
                    complete,
                    queuedEvents()
            );
        }
    }

    private static boolean intersects(Set<BlockPos> positions, Set<BlockPos> affected) {
        for (BlockPos pos : positions) if (affected.contains(pos)) return true;
        return false;
    }

    interface Environment {
        ExplosionRayMarcher.Result trace(Explosive explosive, Set<BlockPos> definitelyRemoved);
        Collection<Explosive> explosivesIn(Set<BlockPos> affected);
    }

    enum Type { INITIAL, TNT_BLOCK, END_CRYSTAL, TNT_MINECART }
    enum Certainty { DEFINITE, POSSIBLE }

    record Explosive(
            String id,
            Vec3d center,
            float power,
            Type type,
            Set<BlockPos> triggerCells,
            boolean movingAfterTrigger
    ) {
        Explosive {
            triggerCells = Set.copyOf(triggerCells);
        }
    }

    record Event(Explosive explosive, int wave, Certainty certainty, boolean estimatedCenter) {}

    record CellImpact(boolean definite, int firstWave, int hitCount) {
        private static CellImpact merge(CellImpact left, CellImpact right) {
            return new CellImpact(left.definite || right.definite,
                    Math.min(left.firstWave, right.firstWave),
                    Math.min(4, left.hitCount + right.hitCount));
        }
    }

    record Result(
            List<Event> events,
            Map<BlockPos, CellImpact> impacts,
            Map<BlockPos, CellImpact> danger,
            Set<BlockPos> definitelyRemoved,
            boolean partial,
            int waves,
            ExplosionLimitReason limitReason,
            boolean complete,
            int queuedEvents
    ) {}

    private record Scheduled(Explosive explosive, Certainty certainty) {
        private static Scheduled stronger(Scheduled left, Scheduled right) {
            return left.certainty == Certainty.DEFINITE ? left : right;
        }
    }
}
