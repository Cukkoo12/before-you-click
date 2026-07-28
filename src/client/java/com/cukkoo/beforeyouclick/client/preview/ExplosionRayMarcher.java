package com.cukkoo.beforeyouclick.client.preview;

import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.LinkedHashSet;
import java.util.Set;

/** Deterministic lower/upper envelope of vanilla's randomized explosion rays. */
final class ExplosionRayMarcher {
    private ExplosionRayMarcher() {}

    static Result trace(Environment environment, Vec3d center, float power) {
        Trace definiteTrace = traceStrength(environment, center, power * 0.7f);
        Trace upperTrace = traceStrength(environment, center, power * 1.3f);
        upperTrace.hit().removeAll(definiteTrace.hit());
        upperTrace.reached().removeAll(definiteTrace.reached());
        return new Result(
                Set.copyOf(definiteTrace.hit()), Set.copyOf(upperTrace.hit()),
                Set.copyOf(definiteTrace.reached()), Set.copyOf(upperTrace.reached()));
    }

    private static Trace traceStrength(Environment environment, Vec3d center, float energy) {
        Set<BlockPos> hit = new LinkedHashSet<>();
        Set<BlockPos> reached = new LinkedHashSet<>();
        for (int x = 0; x < 16; x++) for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) {
            if (x != 0 && x != 15 && y != 0 && y != 15 && z != 0 && z != 15) continue;
            double dx = x / 15.0 * 2.0 - 1.0, dy = y / 15.0 * 2.0 - 1.0, dz = z / 15.0 * 2.0 - 1.0;
            double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
            dx = dx / length * 0.3; dy = dy / length * 0.3; dz = dz / length * 0.3;
            double px = center.x, py = center.y, pz = center.z;
            float remaining = energy;
            while (remaining > 0.0f) {
                BlockPos pos = BlockPos.ofFloored(px, py, pz);
                if (!environment.inBounds(pos)) break;
                float resistance = environment.resistance(pos);
                if (resistance >= 0.0f) remaining -= (resistance + 0.3f) * 0.3f;
                if (remaining > 0.0f) {
                    reached.add(pos.toImmutable());
                    if (environment.isTarget(pos)) hit.add(pos.toImmutable());
                }
                px += dx; py += dy; pz += dz;
                remaining -= 0.225f;
            }
        }
        return new Trace(hit, reached);
    }

    interface Environment {
        boolean inBounds(BlockPos pos);
        float resistance(BlockPos pos);
        boolean isTarget(BlockPos pos);
    }

    record Result(
            Set<BlockPos> definite,
            Set<BlockPos> possible,
            Set<BlockPos> reachedDefinite,
            Set<BlockPos> reachedPossible
    ) {
        Result(Set<BlockPos> definite, Set<BlockPos> possible) {
            this(definite, possible, definite, possible);
        }
    }

    private record Trace(Set<BlockPos> hit, Set<BlockPos> reached) {}
}
