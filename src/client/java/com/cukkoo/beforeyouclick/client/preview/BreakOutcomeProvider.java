package com.cukkoo.beforeyouclick.client.preview;

import com.cukkoo.beforeyouclick.BeforeYouClick;
import com.cukkoo.beforeyouclick.client.config.BycConfig;
import com.cukkoo.beforeyouclick.client.simulation.SimulationOverlay;
import net.minecraft.block.BlockState;
import net.minecraft.block.FallingBlock;
import net.minecraft.block.OperatorBlock;
import net.minecraft.block.ScaffoldingBlock;
import net.minecraft.block.AbstractRailBlock;
import net.minecraft.block.Blocks;
import net.minecraft.block.enums.BedPart;
import net.minecraft.block.enums.DoubleBlockHalf;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.state.property.Properties;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.GameMode;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class BreakOutcomeProvider implements OutcomeProvider {
    @Override
    public boolean supports(MinecraftClient client, HitResult hitResult, BycConfig config) {
        if (!config.enableBreakPreview
                || !(hitResult instanceof BlockHitResult blockHit)
                || client.world == null
                || client.player == null
                || client.interactionManager == null) {
            return false;
        }
        BlockPos target = blockHit.getBlockPos();
        BlockState targetState = client.world.getBlockState(target);
        return canBreakTarget(client, client.world, target, targetState);
    }

    @Override
    public PreviewResult preview(MinecraftClient client, HitResult hitResult, BycConfig config) {
        if (!(hitResult instanceof BlockHitResult blockHit) || client.world == null) {
            return PreviewResult.empty();
        }

        ClientWorld world = client.world;
        BlockPos target = blockHit.getBlockPos().toImmutable();
        BlockState targetState = world.getBlockState(target);
        if (!canBreakTarget(client, world, target, targetState)) {
            return PreviewResult.empty();
        }

        long started = System.nanoTime();
        PreviewResult.Builder builder = PreviewResult.builder(PreviewMode.BREAK, config.maxBreakPositions);
        Set<BlockPos> removed = new LinkedHashSet<>();
        Map<BlockPos, BlockState> originals = new HashMap<>();
        ArrayDeque<Node> queue = new ArrayDeque<>();

        addRemoval(world, target, targetState, PreviewCategory.TARGET, 0, removed, originals, queue, builder);

        while (!queue.isEmpty() && builder.size() < config.maxBreakPositions) {
            Node node = queue.removeFirst();
            BlockState removedState = originals.get(node.pos());

            if (node.depth() >= config.maxBreakDepth) {
                builder.markLimited();
                continue;
            }

            addLinkedHalf(world, target, node, removedState, config, removed, originals, queue, builder);
            addScaffoldingCollapses(
                    world,
                    target,
                    node,
                    config,
                    removed,
                    originals,
                    queue,
                    builder
            );

            Set<BlockPos> neighborCandidates = new LinkedHashSet<>();
            for (Direction direction : Direction.values()) {
                neighborCandidates.add(node.pos().offset(direction));
            }
            if (removedState != null && removedState.getBlock() instanceof AbstractRailBlock) {
                neighborCandidates.addAll(BreakDependencyRules.railNeighborCandidates(node.pos()));
            }

            for (BlockPos neighborPos : neighborCandidates) {
                if (!within(world, target, neighborPos, config.maxBreakDistance)) {
                    continue;
                }
                BlockState neighborState = world.getBlockState(neighborPos);
                if (neighborState.isAir() || removed.contains(neighborPos)) {
                    continue;
                }
                // Scaffolding uses a scheduled support-distance update rather than
                // ordinary canPlaceAt semantics. It is handled as a bounded cluster.
                if (neighborState.getBlock() instanceof ScaffoldingBlock) {
                    continue;
                }

                try {
                    if (neighborState.getBlock() instanceof FallingBlock
                            && willFall(world, neighborPos, removed)) {
                        addRemoval(
                                world,
                                neighborPos,
                                neighborState,
                                PreviewCategory.FALLING,
                                node.depth() + 1,
                                removed,
                                originals,
                                queue,
                                builder
                        );
                        continue;
                    }

                    boolean survives = SimulationOverlay.withRemoved(removed, () ->
                            neighborState.getBlock() instanceof AbstractRailBlock
                                    ? BreakDependencyRules.railSurvives(
                                            neighborState,
                                            world,
                                            neighborPos
                                    )
                                    : neighborState.canPlaceAt(world, neighborPos)
                    );
                    if (!survives) {
                        PreviewCategory category = node.depth() == 0
                                ? PreviewCategory.DIRECT
                                : PreviewCategory.CHAIN;
                        addRemoval(
                                world,
                                neighborPos,
                                neighborState,
                                category,
                                node.depth() + 1,
                                removed,
                                originals,
                                queue,
                                builder
                        );
                    }
                } catch (RuntimeException | LinkageError exception) {
                    BeforeYouClick.LOGGER.debug(
                            "Skipped support simulation for block at {} ({})",
                            neighborPos,
                            neighborState,
                            exception
                    );
                }
            }
        }

        if (!queue.isEmpty()) {
            builder.markLimited();
        }

        PreviewResult result = builder.build();
        BeforeYouClick.LOGGER.debug(
                "Break preview at {} found {} cells in {} μs",
                target,
                result.cells().size(),
                (System.nanoTime() - started) / 1_000
        );
        return result;
    }

    private static void addScaffoldingCollapses(
            ClientWorld world,
            BlockPos target,
            Node source,
            BycConfig config,
            Set<BlockPos> removed,
            Map<BlockPos, BlockState> originals,
            ArrayDeque<Node> queue,
            PreviewResult.Builder builder
    ) {
        Set<BlockPos> cluster = collectScaffoldingCluster(
                world,
                target,
                source.pos(),
                removed,
                config,
                builder
        );
        if (cluster.isEmpty()) {
            return;
        }

        Set<BlockPos> unstable = SimulationOverlay.withRemoved(removed, () ->
                BreakDependencyRules.unstableScaffolding(
                        cluster,
                        pos -> BreakDependencyRules.hasVanillaScaffoldingGroundSupport(world, pos)
                )
        );
        List<BlockPos> ordered = new ArrayList<>(unstable);
        ordered.sort(Comparator.comparingDouble(target::getSquaredDistance));
        for (BlockPos pos : ordered) {
            if (removed.contains(pos)) {
                continue;
            }
            PreviewCategory category = source.depth() == 0
                    && pos.equals(source.pos().up())
                    ? PreviewCategory.DIRECT
                    : PreviewCategory.CHAIN;
            if (!addRemoval(
                    world,
                    pos,
                    world.getBlockState(pos),
                    category,
                    source.depth() + 1,
                    removed,
                    originals,
                    queue,
                    builder
            )) {
                builder.markLimited();
                return;
            }
        }
    }

    private static Set<BlockPos> collectScaffoldingCluster(
            ClientWorld world,
            BlockPos target,
            BlockPos changedPos,
            Set<BlockPos> removed,
            BycConfig config,
            PreviewResult.Builder builder
    ) {
        int scanLimit = Math.min(4096, Math.max(64, config.maxBreakPositions * 8));
        Set<BlockPos> cluster = new LinkedHashSet<>();
        Set<BlockPos> visited = new LinkedHashSet<>();
        ArrayDeque<BlockPos> scan = new ArrayDeque<>();

        for (Direction direction : Direction.values()) {
            scan.addLast(changedPos.offset(direction).toImmutable());
        }

        while (!scan.isEmpty() && visited.size() < scanLimit) {
            BlockPos pos = scan.removeFirst();
            if (!visited.add(pos)
                    || removed.contains(pos)
                    || !within(world, target, pos, config.maxBreakDistance)) {
                continue;
            }
            if (!world.getBlockState(pos).isOf(Blocks.SCAFFOLDING)) {
                continue;
            }

            cluster.add(pos);
            for (Direction direction : Direction.values()) {
                scan.addLast(pos.offset(direction).toImmutable());
            }
        }

        if (!scan.isEmpty()) {
            builder.markLimited();
        }
        return cluster;
    }

    private static boolean canBreakTarget(
            MinecraftClient client,
            ClientWorld world,
            BlockPos target,
            BlockState targetState
    ) {
        if (targetState.isAir()
                || client.player == null
                || client.interactionManager == null
                || !world.getWorldBorder().contains(target)) {
            return false;
        }

        GameMode gameMode = client.interactionManager.getCurrentGameMode();
        if (gameMode == null
                || client.player.isBlockBreakingRestricted(world, target, gameMode)
                || (!gameMode.isCreative() && targetState.getHardness(world, target) < 0.0f)
                || !client.player.getMainHandStack().getItem().canMine(
                        targetState,
                        world,
                        target,
                        client.player
                )) {
            return false;
        }

        return !(targetState.getBlock() instanceof OperatorBlock)
                || client.player.isCreativeLevelTwoOp();
    }

    private static void addLinkedHalf(
            ClientWorld world,
            BlockPos target,
            Node source,
            BlockState state,
            BycConfig config,
            Set<BlockPos> removed,
            Map<BlockPos, BlockState> originals,
            ArrayDeque<Node> queue,
            PreviewResult.Builder builder
    ) {
        if (state == null) {
            return;
        }

        BlockPos other = null;
        if (state.contains(Properties.DOUBLE_BLOCK_HALF)) {
            DoubleBlockHalf half = state.get(Properties.DOUBLE_BLOCK_HALF);
            other = half == DoubleBlockHalf.LOWER ? source.pos().up() : source.pos().down();
        } else if (state.contains(Properties.BED_PART) && state.contains(Properties.HORIZONTAL_FACING)) {
            BedPart part = state.get(Properties.BED_PART);
            Direction facing = state.get(Properties.HORIZONTAL_FACING);
            other = part == BedPart.FOOT
                    ? source.pos().offset(facing)
                    : source.pos().offset(facing.getOpposite());
        }

        if (other == null
                || removed.contains(other)
                || !within(world, target, other, config.maxBreakDistance)) {
            return;
        }

        BlockState otherState = world.getBlockState(other);
        if (otherState.isAir() || otherState.getBlock() != state.getBlock()) {
            return;
        }

        PreviewCategory category = source.depth() == 0
                ? PreviewCategory.DIRECT
                : PreviewCategory.CHAIN;
        addRemoval(
                world,
                other,
                otherState,
                category,
                source.depth() + 1,
                removed,
                originals,
                queue,
                builder
        );
    }

    private static boolean willFall(ClientWorld world, BlockPos pos, Set<BlockPos> removed) {
        return SimulationOverlay.withRemoved(removed, () -> {
            BlockState below = world.getBlockState(pos.down());
            return below.isAir()
                    || below.isReplaceable()
                    || !below.getFluidState().isEmpty();
        });
    }

    private static boolean addRemoval(
            ClientWorld world,
            BlockPos pos,
            BlockState originalState,
            PreviewCategory category,
            int depth,
            Set<BlockPos> removed,
            Map<BlockPos, BlockState> originals,
            ArrayDeque<Node> queue,
            PreviewResult.Builder builder
    ) {
        BlockPos immutable = pos.toImmutable();
        if (removed.contains(immutable)) {
            builder.add(immutable, category, originalState);
            return true;
        }
        if (!world.isInBuildLimit(immutable)) {
            return false;
        }
        if (!builder.add(immutable, category, originalState)) {
            return false;
        }
        removed.add(immutable);
        originals.put(immutable, originalState);
        queue.addLast(new Node(immutable, depth));
        return true;
    }

    private static boolean within(ClientWorld world, BlockPos origin, BlockPos candidate, int maxDistance) {
        return world.isInBuildLimit(candidate)
                && origin.getSquaredDistance(candidate) <= (double) maxDistance * maxDistance;
    }

    private record Node(BlockPos pos, int depth) {
    }
}
