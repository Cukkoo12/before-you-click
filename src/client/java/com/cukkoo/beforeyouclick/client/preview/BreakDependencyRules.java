package com.cukkoo.beforeyouclick.client.preview;

import net.minecraft.block.AbstractRailBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.enums.RailShape;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.WorldView;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

final class BreakDependencyRules {
    private static final int SCAFFOLDING_MAX_DISTANCE = 7;

    private BreakDependencyRules() {
    }

    static boolean railSurvives(BlockState state, WorldView world, BlockPos pos) {
        if (!(state.getBlock() instanceof AbstractRailBlock rail)) {
            return state.canPlaceAt(world, pos);
        }
        if (!Block.hasTopRim(world, pos.down())) {
            return false;
        }

        RailShape shape = state.get(rail.getShapeProperty());
        Direction ascendingSupport = ascendingSupportDirection(shape);
        return ascendingSupport == null
                || Block.hasTopRim(world, pos.offset(ascendingSupport));
    }

    static Direction ascendingSupportDirection(RailShape shape) {
        return switch (shape) {
            case ASCENDING_EAST -> Direction.EAST;
            case ASCENDING_WEST -> Direction.WEST;
            case ASCENDING_NORTH -> Direction.NORTH;
            case ASCENDING_SOUTH -> Direction.SOUTH;
            default -> null;
        };
    }

    static List<BlockPos> railNeighborCandidates(BlockPos railPos) {
        List<BlockPos> candidates = new ArrayList<>(12);
        for (Direction direction : Direction.Type.HORIZONTAL) {
            BlockPos adjacent = railPos.offset(direction);
            candidates.add(adjacent);
            candidates.add(adjacent.up());
            candidates.add(adjacent.down());
        }
        return candidates;
    }

    /**
     * Recomputes vanilla scaffolding distance without trusting stale DISTANCE
     * properties. Vertical support propagates upward at zero cost and horizontal
     * support costs one; distance seven is unstable.
     */
    static Set<BlockPos> unstableScaffolding(
            Set<BlockPos> cluster,
            Predicate<BlockPos> hasGroundSupport
    ) {
        Map<BlockPos, Integer> distance = new HashMap<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();

        for (BlockPos pos : cluster) {
            BlockPos immutable = pos.toImmutable();
            if (hasGroundSupport.test(immutable)) {
                distance.put(immutable, 0);
                queue.addLast(immutable);
            }
        }

        while (!queue.isEmpty()) {
            BlockPos pos = queue.removeFirst();
            int current = distance.get(pos);

            BlockPos above = pos.up();
            if (cluster.contains(above) && improve(distance, above, current)) {
                queue.addFirst(above.toImmutable());
            }

            if (current + 1 >= SCAFFOLDING_MAX_DISTANCE) {
                continue;
            }
            for (Direction direction : Direction.Type.HORIZONTAL) {
                BlockPos adjacent = pos.offset(direction);
                if (cluster.contains(adjacent) && improve(distance, adjacent, current + 1)) {
                    queue.addLast(adjacent.toImmutable());
                }
            }
        }

        Set<BlockPos> unstable = new LinkedHashSet<>();
        for (BlockPos pos : cluster) {
            if (distance.getOrDefault(pos, SCAFFOLDING_MAX_DISTANCE)
                    >= SCAFFOLDING_MAX_DISTANCE) {
                unstable.add(pos.toImmutable());
            }
        }
        return unstable;
    }

    static boolean hasVanillaScaffoldingGroundSupport(
            WorldView world,
            BlockPos pos
    ) {
        BlockPos below = pos.down();
        BlockState belowState = world.getBlockState(below);
        return !belowState.isOf(Blocks.SCAFFOLDING) && Block.hasTopRim(world, below);
    }

    private static boolean improve(Map<BlockPos, Integer> distance, BlockPos pos, int candidate) {
        BlockPos immutable = pos.toImmutable();
        int previous = distance.getOrDefault(immutable, Integer.MAX_VALUE);
        if (candidate >= previous) {
            return false;
        }
        distance.put(immutable, candidate);
        return true;
    }
}
