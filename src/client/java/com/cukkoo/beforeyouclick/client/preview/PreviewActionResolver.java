package com.cukkoo.beforeyouclick.client.preview;

import com.cukkoo.beforeyouclick.client.config.BycConfig;
import net.minecraft.block.BedBlock;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.RespawnAnchorBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.EntityBucketItem;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;

/**
 * Chooses the supported outcome which would win Minecraft's main-hand then
 * off-hand use order. Break preview remains a fallback when the selected
 * interaction preview is disabled.
 */
final class PreviewActionResolver {
    private PreviewActionResolver() {
    }

    static Action resolve(MinecraftClient client, HitResult hitResult, BycConfig config) {
        if (client.player == null || client.world == null) {
            return Action.BREAK;
        }

        if (hitResult instanceof EntityHitResult entityHit
                && entityHit.getEntity() instanceof EndCrystalEntity) {
            return Action.EXPLOSION;
        }
        if (!(hitResult instanceof BlockHitResult blockHit)) {
            return Action.BREAK;
        }

        BlockState state = client.world.getBlockState(blockHit.getBlockPos());
        ItemStack mainHand = client.player.getMainHandStack();
        ItemStack offHand = client.player.getOffHandStack();
        boolean skipsBlockInteraction = client.player.shouldCancelInteraction()
                && (!mainHand.isEmpty() || !offHand.isEmpty());

        if (!skipsBlockInteraction) {
            if (state.getBlock() instanceof BedBlock
                    && !client.world.getDimension().bedWorks()) {
                return Action.EXPLOSION;
            }

            if (state.isOf(Blocks.RESPAWN_ANCHOR)
                    && state.contains(RespawnAnchorBlock.CHARGES)
                    && state.get(RespawnAnchorBlock.CHARGES) > 0
                    && !client.world.getDimension().respawnAnchorWorks()) {
                int charges = state.get(RespawnAnchorBlock.CHARGES);
                boolean canCharge = charges < RespawnAnchorBlock.MAX_CHARGES;

                if (canCharge && isGlowstone(mainHand)) {
                    return Action.BREAK;
                }
                // Vanilla runs the anchor's default block action during the main-hand
                // pass. A charged invalid-dimension anchor therefore explodes before an
                // off-hand glowstone stack can be attempted.
                return Action.EXPLOSION;
            }
        }

        if (state.isOf(Blocks.TNT)) {
            Action heldAction = firstHeldAction(mainHand, offHand, skipsBlockInteraction);
            if (heldAction != Action.BREAK) {
                return heldAction;
            }
            if (!skipsBlockInteraction && config.previewTntWithoutIgniter) {
                return Action.EXPLOSION;
            }
            return Action.BREAK;
        }

        return firstFluidAction(mainHand, offHand);
    }

    private static Action firstHeldAction(
            ItemStack mainHand,
            ItemStack offHand,
            boolean skipsBlockInteraction
    ) {
        return selectHeldAction(
                isFluidBucket(mainHand),
                isIgniter(mainHand),
                isFluidBucket(offHand),
                isIgniter(offHand),
                skipsBlockInteraction
        );
    }

    static Action selectHeldAction(
            boolean mainFluid,
            boolean mainIgniter,
            boolean offFluid,
            boolean offIgniter,
            boolean skipsBlockInteraction
    ) {
        if (mainFluid) {
            return Action.LIQUID;
        }
        if (mainIgniter) {
            return skipsBlockInteraction ? Action.BREAK : Action.EXPLOSION;
        }
        if (offFluid) {
            return Action.LIQUID;
        }
        if (offIgniter) {
            return skipsBlockInteraction ? Action.BREAK : Action.EXPLOSION;
        }
        return Action.BREAK;
    }

    private static Action firstFluidAction(ItemStack mainHand, ItemStack offHand) {
        if (isFluidBucket(mainHand)) {
            return Action.LIQUID;
        }
        // An igniter normally consumes the main-hand use by placing fire, so an
        // off-hand bucket should not be advertised as the winning action.
        if (isIgniter(mainHand)) {
            return Action.BREAK;
        }
        if (isFluidBucket(offHand)) {
            return Action.LIQUID;
        }
        return Action.BREAK;
    }

    static boolean isFluidBucket(ItemStack stack) {
        return bucketFlags(stack.isOf(Items.WATER_BUCKET), stack.isOf(Items.LAVA_BUCKET),
                stack.getItem() instanceof EntityBucketItem);
    }

    static boolean bucketFlags(boolean water, boolean lava, boolean entityBucket) {
        return water || lava || entityBucket;
    }

    private static boolean isIgniter(ItemStack stack) {
        return stack.isOf(Items.FLINT_AND_STEEL) || stack.isOf(Items.FIRE_CHARGE);
    }

    private static boolean isGlowstone(ItemStack stack) {
        return stack.isOf(Items.GLOWSTONE);
    }

    enum Action {
        BREAK,
        LIQUID,
        EXPLOSION;

        boolean allows(OutcomeProvider provider) {
            if (provider instanceof BreakOutcomeProvider) {
                return true;
            }
            return switch (this) {
                case BREAK -> false;
                case LIQUID -> provider instanceof LiquidOutcomeProvider;
                case EXPLOSION -> provider instanceof ExplosionOutcomeProvider;
            };
        }
    }
}
