package com.cukkoo.beforeyouclick.client.mixin;

import com.cukkoo.beforeyouclick.client.simulation.SimulationOverlay;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(World.class)
public abstract class WorldBlockStateMixin {
    @Inject(method = "getBlockState", at = @At("HEAD"), cancellable = true)
    private void beforeyouclick$overlayRemovedBlocks(
            BlockPos pos,
            CallbackInfoReturnable<BlockState> callback
    ) {
        if (SimulationOverlay.isRemoved(pos)) {
            callback.setReturnValue(Blocks.AIR.getDefaultState());
        }
    }
}
