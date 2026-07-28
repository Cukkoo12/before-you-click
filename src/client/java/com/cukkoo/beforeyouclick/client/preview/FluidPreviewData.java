package com.cukkoo.beforeyouclick.client.preview;

import net.minecraft.block.BlockState;
import net.minecraft.fluid.FluidState;

public record FluidPreviewData(
        FluidState fluidState,
        BlockState reactionResult,
        boolean entityRelease
) {
}
