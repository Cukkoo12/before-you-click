package com.cukkoo.beforeyouclick.client.preview;

import com.cukkoo.beforeyouclick.client.config.BycConfig;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.FluidFillable;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.fluid.FlowableFluid;
import net.minecraft.fluid.Fluid;
import net.minecraft.fluid.FluidState;
import net.minecraft.fluid.Fluids;
import net.minecraft.item.EntityBucketItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShapes;

public final class LiquidOutcomeProvider implements OutcomeProvider {
    @Override
    public boolean supports(MinecraftClient client, HitResult hitResult, BycConfig config) {
        return config.enableLiquidPreview && hitResult instanceof BlockHitResult
                && selectedFluid(client) != null;
    }

    @Override
    public PreviewResult preview(MinecraftClient client, HitResult hitResult, BycConfig config) {
        if (!(hitResult instanceof BlockHitResult hit) || client.world == null || client.player == null) {
            return PreviewResult.empty();
        }
        SelectedFluid selected = selectedFluid(client);
        if (selected == null) return PreviewResult.empty();

        ClientWorld world = client.world;
        BlockState hitState = world.getBlockState(hit.getBlockPos());
        BlockPos source = sourcePosition(client.player, world, hit, selected.kind(), hitState);
        PreviewResult.Builder builder = PreviewResult.builder(PreviewMode.LIQUID, config.maxLiquidPositions);

        if (selected.kind() == FluidPreviewSimulator.Kind.WATER && world.getDimension().ultrawarm()) {
            builder.add(source, PreviewCategory.LIQUID_REACTION, world.getBlockState(source));
            builder.note("hud.beforeyouclick.note.water_evaporates");
            return builder.build();
        }
        if (!world.isInBuildLimit(source) || !canOccupy(client.player, world, source, selected.kind())) {
            builder.add(source, PreviewCategory.LIQUID_BLOCKED, world.getBlockState(source));
            builder.note("hud.beforeyouclick.note.blocked");
            return builder.build();
        }

        FluidPreviewSimulator.Result result = FluidPreviewSimulator.simulate(
                environment(client.player, world), source, selected.kind(),
                config.maxLiquidPositions, config.maxLiquidDistance,
                config.maxLiquidVerticalDrop, config.maxLiquidPositions * 24
        );
        FlowableFluid fluid = selected.kind() == FluidPreviewSimulator.Kind.WATER
                ? Fluids.FLOWING_WATER : Fluids.FLOWING_LAVA;
        for (var entry : result.cells().entrySet()) {
            FluidPreviewSimulator.Cell cell = entry.getValue();
            FluidState state = cell.source()
                    ? fluid.getStill(false)
                    : fluid.getFlowing(cell.level(), cell.falling());
            PreviewCategory category = cell.source() ? PreviewCategory.LIQUID_SOURCE
                    : cell.falling() ? PreviewCategory.LIQUID_DROP
                    : cell.definite() ? PreviewCategory.LIQUID_FLOW
                    : PreviewCategory.LIQUID_POSSIBLE;
            builder.addFluid(entry.getKey(), category, world.getBlockState(entry.getKey()),
                    new FluidPreviewData(state, null, selected.entityRelease() && cell.source()));
        }
        for (var entry : result.reactions().entrySet()) {
            FluidPreviewSimulator.ReactionImpact impact = entry.getValue();
            BlockState reaction = switch (impact.reaction()) {
                case COBBLESTONE -> Blocks.COBBLESTONE.getDefaultState();
                case OBSIDIAN -> Blocks.OBSIDIAN.getDefaultState();
                case STONE -> Blocks.STONE.getDefaultState();
            };
            builder.addFluid(entry.getKey(),
                    impact.definite() ? PreviewCategory.LIQUID_REACTION
                            : PreviewCategory.LIQUID_REACTION_POSSIBLE,
                    world.getBlockState(entry.getKey()), new FluidPreviewData(Fluids.EMPTY.getDefaultState(), reaction, false));
        }
        if (result.limited()) builder.markLimited();
        builder.note(result.limited()
                ? "hud.beforeyouclick.note.liquid_partial_estimate"
                : selected.entityRelease()
                ? "hud.beforeyouclick.note.entity_bucket"
                : "hud.beforeyouclick.note.liquid_estimate");
        return builder.build();
    }

    private static FluidPreviewSimulator.Environment environment(PlayerEntity player, ClientWorld world) {
        return new FluidPreviewSimulator.Environment() {
            public boolean isInBuildLimit(BlockPos pos) { return world.isInBuildLimit(pos); }
            public boolean canOccupy(BlockPos pos, FluidPreviewSimulator.Kind kind) {
                return LiquidOutcomeProvider.canOccupy(player, world, pos, kind);
            }
            public boolean receivesFlow(BlockPos from, BlockPos to, Direction direction) {
                BlockState a = world.getBlockState(from), b = world.getBlockState(to);
                return !VoxelShapes.adjacentSidesCoverSquare(
                        a.getCollisionShape(world, from), b.getCollisionShape(world, to), direction);
            }
            public FluidPreviewSimulator.ExistingFluid existingFluid(BlockPos pos) {
                FluidState state = world.getFluidState(pos);
                if (state.isEmpty()) return FluidPreviewSimulator.ExistingFluid.EMPTY;
                FluidPreviewSimulator.Kind kind = state.isIn(FluidTags.WATER)
                        ? FluidPreviewSimulator.Kind.WATER
                        : state.isIn(FluidTags.LAVA) ? FluidPreviewSimulator.Kind.LAVA : null;
                if (kind == null) return FluidPreviewSimulator.ExistingFluid.EMPTY;
                return new FluidPreviewSimulator.ExistingFluid(kind, Math.max(1, state.getLevel()), state.isStill());
            }
            public boolean ultrawarm() { return world.getDimension().ultrawarm(); }
        };
    }

    private static BlockPos sourcePosition(PlayerEntity player, ClientWorld world, BlockHitResult hit,
                                           FluidPreviewSimulator.Kind kind, BlockState state) {
        Fluid fluid = kind == FluidPreviewSimulator.Kind.WATER ? Fluids.WATER : Fluids.LAVA;
        BlockPos pos = hit.getBlockPos();
        return (state.isAir() || state.canBucketPlace(fluid) || canFill(player, world, pos, state, fluid))
                ? pos.toImmutable() : pos.offset(hit.getSide()).toImmutable();
    }

    private static boolean canOccupy(PlayerEntity player, ClientWorld world, BlockPos pos,
                                     FluidPreviewSimulator.Kind kind) {
        if (!world.isInBuildLimit(pos)) return false;
        Fluid fluid = kind == FluidPreviewSimulator.Kind.WATER ? Fluids.WATER : Fluids.LAVA;
        BlockState state = world.getBlockState(pos);
        FluidState existing = state.getFluidState();
        if (!existing.isEmpty()) return (kind == FluidPreviewSimulator.Kind.WATER && existing.isIn(FluidTags.WATER))
                || (kind == FluidPreviewSimulator.Kind.LAVA && existing.isIn(FluidTags.LAVA));
        return canFill(player, world, pos, state, fluid)
                || state.isAir() || state.isReplaceable() || state.canBucketPlace(fluid);
    }

    private static boolean canFill(PlayerEntity player, ClientWorld world, BlockPos pos,
                                   BlockState state, Fluid fluid) {
        return state.getBlock() instanceof FluidFillable fillable
                && fillable.canFillWithFluid(player, world, pos, state, fluid);
    }

    static boolean isEntityBucket(ItemStack stack) {
        return stack.getItem() instanceof EntityBucketItem;
    }

    static boolean withinHorizontal(BlockPos origin, BlockPos candidate, int maxDistance) {
        long x = (long) candidate.getX() - origin.getX();
        long z = (long) candidate.getZ() - origin.getZ();
        return x * x + z * z <= (long) maxDistance * maxDistance;
    }

    private static SelectedFluid selectedFluid(MinecraftClient client) {
        if (client.player == null) return null;
        SelectedFluid main = fromStack(client.player.getMainHandStack());
        return main != null ? main : fromStack(client.player.getOffHandStack());
    }

    private static SelectedFluid fromStack(ItemStack stack) {
        if (stack.isOf(Items.LAVA_BUCKET)) return new SelectedFluid(FluidPreviewSimulator.Kind.LAVA, false);
        if (stack.isOf(Items.WATER_BUCKET)) return new SelectedFluid(FluidPreviewSimulator.Kind.WATER, false);
        if (isEntityBucket(stack)) return new SelectedFluid(FluidPreviewSimulator.Kind.WATER, true);
        return null;
    }

    private record SelectedFluid(FluidPreviewSimulator.Kind kind, boolean entityRelease) {}
}
