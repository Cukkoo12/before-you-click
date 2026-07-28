package com.cukkoo.beforeyouclick.client.preview;

import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

import java.util.ArrayDeque;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Bounded, read-only reproduction of FlowableFluid's level propagation and
 * slope-distance direction selection. World-specific collision and fill rules
 * are supplied by the environment adapter.
 */
final class FluidPreviewSimulator {
    private FluidPreviewSimulator() {
    }

    static Result simulate(
            Environment environment,
            BlockPos source,
            Kind kind,
            int maxPositions,
            int maxHorizontalDistance,
            int maxVerticalDrop,
            int maxSteps
    ) {
        Simulation simulation = new Simulation(
                environment,
                source.toImmutable(),
                kind,
                Math.max(1, maxPositions),
                Math.max(1, maxHorizontalDistance),
                Math.max(1, maxVerticalDrop),
                Math.max(1, maxSteps)
        );
        simulation.offer(source, new Cell(8, false, true, true), null);
        simulation.run();
        return simulation.result();
    }

    enum Kind {
        WATER(1, 4),
        LAVA(2, 2);

        private final int normalLevelDecrease;
        private final int normalSlopeDistance;

        Kind(int normalLevelDecrease, int normalSlopeDistance) {
            this.normalLevelDecrease = normalLevelDecrease;
            this.normalSlopeDistance = normalSlopeDistance;
        }

        int levelDecrease(boolean ultrawarm) {
            return this == LAVA && ultrawarm ? 1 : normalLevelDecrease;
        }

        int slopeDistance(boolean ultrawarm) {
            return this == LAVA && ultrawarm ? 4 : normalSlopeDistance;
        }
    }

    record Cell(int level, boolean falling, boolean source, boolean definite) {
        Cell(int level, boolean falling, boolean source) {
            this(level, falling, source, true);
        }
        Cell {
            if (level < 1 || level > 8) {
                throw new IllegalArgumentException("Fluid level must be between 1 and 8");
            }
        }

        float height() {
            return falling ? 1.0f : level / 9.0f;
        }
    }

    record ExistingFluid(Kind kind, int level, boolean still) {
        static final ExistingFluid EMPTY = new ExistingFluid(null, 0, false);

        boolean isEmpty() {
            return kind == null;
        }
    }

    enum Reaction {
        COBBLESTONE,
        OBSIDIAN,
        STONE
    }

    record ReactionImpact(Reaction reaction, boolean definite) {}

    record Result(
            Map<BlockPos, Cell> cells,
            Map<BlockPos, ReactionImpact> reactions,
            boolean limited
    ) {
        Result {
            cells = Map.copyOf(cells);
            reactions = Map.copyOf(reactions);
        }
    }

    interface Environment {
        boolean isInBuildLimit(BlockPos pos);

        boolean canOccupy(BlockPos pos, Kind kind);

        boolean receivesFlow(BlockPos from, BlockPos to, Direction direction);

        ExistingFluid existingFluid(BlockPos pos);

        boolean ultrawarm();
    }

    private static final class Simulation {
        private static final Direction[] REACTION_DIRECTIONS = {
                Direction.DOWN,
                Direction.NORTH,
                Direction.SOUTH,
                Direction.WEST,
                Direction.EAST
        };

        private final Environment environment;
        private final BlockPos source;
        private final Kind kind;
        private final int maxPositions;
        private final int maxHorizontalDistance;
        private final int maxVerticalDrop;
        private final int maxSteps;
        private final Map<BlockPos, Cell> cells = new LinkedHashMap<>();
        private final Map<BlockPos, ReactionImpact> reactions = new LinkedHashMap<>();
        private final ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        private boolean limited;
        private int steps;

        private Simulation(
                Environment environment,
                BlockPos source,
                Kind kind,
                int maxPositions,
                int maxHorizontalDistance,
                int maxVerticalDrop,
                int maxSteps
        ) {
            this.environment = environment;
            this.source = source;
            this.kind = kind;
            this.maxPositions = maxPositions;
            this.maxHorizontalDistance = maxHorizontalDistance;
            this.maxVerticalDrop = maxVerticalDrop;
            this.maxSteps = maxSteps;
        }

        private void run() {
            while (!queue.isEmpty()) {
                if (steps++ >= maxSteps) {
                    limited = true;
                    break;
                }

                BlockPos pos = queue.removeFirst();
                Cell cell = cells.get(pos);
                if (cell == null || reactions.containsKey(pos)) {
                    continue;
                }

                applyNeighborReactions(pos);
                cell = cells.get(pos);
                if (cell == null || reactions.containsKey(pos)) {
                    continue;
                }

                BlockPos below = pos.down();
                if (canFlow(pos, below, Direction.DOWN,
                        new Cell(8, true, false, cell.definite()))) {
                    offer(below, new Cell(8, true, false, cell.definite()), Direction.DOWN);
                    continue;
                }

                int nextLevel = cell.falling()
                        ? 7
                        : cell.level() - kind.levelDecrease(environment.ultrawarm());
                if (nextLevel <= 0) {
                    continue;
                }

                Cell horizontal = new Cell(nextLevel, false, false, cell.definite());
                Map<Direction, Integer> directions = spreadDirections(pos, horizontal);
                // Vanilla emits every tied direction when no downhill route exists
                // (the stable flat-ground diamond). Finite tied slope routes can
                // suppress one another as their scheduled updates reach the drop,
                // so those branches remain conservative/possible.
                boolean stableFlatTie = directions.values().stream()
                        .allMatch(distance -> distance == Integer.MAX_VALUE);
                boolean branchDefinite = cell.definite()
                        && (directions.size() == 1 || stableFlatTie);
                for (Direction direction : directions.keySet()) {
                    offer(pos.offset(direction),
                            new Cell(nextLevel, false, false, branchDefinite), direction);
                }
            }
        }

        private Map<Direction, Integer> spreadDirections(BlockPos pos, Cell candidate) {
            Map<Direction, Integer> selected = new EnumMap<>(Direction.class);
            int bestDistance = Integer.MAX_VALUE;

            for (Direction direction : Direction.Type.HORIZONTAL) {
                BlockPos next = pos.offset(direction);
                if (!canFlow(pos, next, direction, candidate)) {
                    continue;
                }

                int distance;
                if (canFlowDownFrom(next)) {
                    distance = 0;
                } else {
                    distance = minFlowDownDistance(
                            next,
                            1,
                            direction.getOpposite(),
                            pos
                    );
                }

                if (distance < bestDistance) {
                    selected.clear();
                    bestDistance = distance;
                }
                if (distance <= bestDistance) {
                    selected.put(direction, distance);
                }
            }
            return selected;
        }

        private int minFlowDownDistance(
                BlockPos pos,
                int depth,
                Direction cameFrom,
                BlockPos searchOrigin
        ) {
            int best = Integer.MAX_VALUE;
            for (Direction direction : Direction.Type.HORIZONTAL) {
                if (direction == cameFrom) {
                    continue;
                }

                BlockPos next = pos.offset(direction);
                if (!withinHorizontal(searchOrigin, next)
                        || !canFlowThroughForSlope(pos, next, direction)) {
                    continue;
                }
                if (canFlowDownFrom(next)) {
                    return depth;
                }
                if (depth < kind.slopeDistance(environment.ultrawarm())) {
                    best = Math.min(
                            best,
                            minFlowDownDistance(
                                    next,
                                    depth + 1,
                                    direction.getOpposite(),
                                    searchOrigin
                            )
                    );
                }
            }
            return best;
        }

        private boolean canFlowDownFrom(BlockPos pos) {
            BlockPos below = pos.down();
            return withinSafety(below)
                    && canFlowThroughForSlope(pos, below, Direction.DOWN);
        }

        private boolean canFlowThroughForSlope(
                BlockPos from,
                BlockPos to,
                Direction direction
        ) {
            if (!environment.isInBuildLimit(to)
                    || reactions.containsKey(to)
                    || !environment.receivesFlow(from, to, direction)) {
                return false;
            }

            ExistingFluid existing = fluidAt(to);
            if (!existing.isEmpty()) {
                return existing.kind() != kind && reactionForEntry(existing, direction) != null;
            }
            return environment.canOccupy(to, kind);
        }

        private boolean canFlow(
                BlockPos from,
                BlockPos to,
                Direction direction,
                Cell candidate
        ) {
            if (!withinSafety(to)
                    || !environment.isInBuildLimit(to)
                    || reactions.containsKey(to)
                    || !environment.receivesFlow(from, to, direction)) {
                return false;
            }

            ExistingFluid existing = fluidAt(to);
            if (!existing.isEmpty()) {
                if (existing.kind() != kind) {
                    return reactionForEntry(existing, direction) != null;
                }
                if (existing.still()) {
                    return false;
                }
                Cell simulated = cells.get(to);
                return simulated == null
                        || candidate.level() > simulated.level()
                        || (candidate.falling() && !simulated.falling());
            }
            return environment.canOccupy(to, kind);
        }

        private void offer(BlockPos pos, Cell candidate, Direction direction) {
            BlockPos immutable = pos.toImmutable();
            if (!withinSafety(immutable)) {
                limited = true;
                return;
            }

            ExistingFluid existing = fluidAt(immutable);
            if (!existing.isEmpty() && existing.kind() != kind) {
                Reaction reaction = reactionForEntry(existing, direction);
                if (reaction != null) {
                    reactions.merge(immutable,
                            new ReactionImpact(reaction, candidate.definite()),
                            (old, incoming) -> new ReactionImpact(
                                    incoming.reaction(), old.definite() || incoming.definite()));
                    cells.remove(immutable);
                }
                return;
            }

            Cell previous = cells.get(immutable);
            if (previous != null) {
                if (previous.source()) return;
                int mergedLevel = Math.max(previous.level(), candidate.level());
                boolean mergedFalling = previous.level() > candidate.level()
                        ? previous.falling()
                        : candidate.level() > previous.level()
                        ? candidate.falling()
                        : previous.falling() || candidate.falling();
                Cell merged = new Cell(mergedLevel, mergedFalling, false,
                        previous.definite() || candidate.definite());
                if (merged.equals(previous)) return;
                candidate = merged;
            }
            if (previous == null && cells.size() >= maxPositions) {
                limited = true;
                return;
            }

            cells.put(immutable, candidate);
            queue.addLast(immutable);
        }

        private void applyNeighborReactions(BlockPos changedPos) {
            ExistingFluid changed = fluidAt(changedPos);
            if (changed.isEmpty()) {
                return;
            }

            if (changed.kind() == Kind.LAVA) {
                for (Direction direction : REACTION_DIRECTIONS) {
                    ExistingFluid adjacent = fluidAt(changedPos.offset(direction));
                    if (adjacent.kind() == Kind.WATER) {
                        Cell cause = cells.get(changedPos);
                        reactLava(changedPos, changed, cause == null || cause.definite());
                        return;
                    }
                }
                return;
            }

            for (Direction direction : REACTION_DIRECTIONS) {
                BlockPos adjacentPos = changedPos.offset(direction);
                ExistingFluid adjacent = fluidAt(adjacentPos);
                if (adjacent.kind() == Kind.LAVA) {
                    Cell cause = cells.get(changedPos);
                    reactLava(adjacentPos, adjacent, cause == null || cause.definite());
                }
            }
        }

        private void reactLava(BlockPos lavaPos, ExistingFluid lava, boolean definite) {
            reactions.put(
                    lavaPos.toImmutable(),
                    new ReactionImpact(
                            lava.still() ? Reaction.OBSIDIAN : Reaction.COBBLESTONE,
                            definite)
            );
            cells.remove(lavaPos);
        }

        private Reaction reactionForEntry(ExistingFluid existing, Direction direction) {
            if (kind == Kind.WATER && existing.kind() == Kind.LAVA) {
                return existing.still() ? Reaction.OBSIDIAN : Reaction.COBBLESTONE;
            }
            if (kind == Kind.LAVA
                    && existing.kind() == Kind.WATER
                    && direction == Direction.DOWN) {
                return Reaction.STONE;
            }
            return null;
        }

        private ExistingFluid fluidAt(BlockPos pos) {
            if (reactions.containsKey(pos)) {
                return ExistingFluid.EMPTY;
            }
            Cell simulated = cells.get(pos);
            if (simulated != null) {
                return new ExistingFluid(kind, simulated.level(), simulated.source());
            }
            return environment.existingFluid(pos);
        }

        private boolean withinSafety(BlockPos pos) {
            if (source.getY() - pos.getY() > maxVerticalDrop) {
                return false;
            }
            return withinHorizontal(source, pos);
        }

        private boolean withinHorizontal(BlockPos origin, BlockPos pos) {
            long deltaX = (long) pos.getX() - origin.getX();
            long deltaZ = (long) pos.getZ() - origin.getZ();
            return deltaX * deltaX + deltaZ * deltaZ
                    <= (long) maxHorizontalDistance * maxHorizontalDistance;
        }

        private Result result() {
            return new Result(cells, reactions, limited || !queue.isEmpty());
        }
    }
}
