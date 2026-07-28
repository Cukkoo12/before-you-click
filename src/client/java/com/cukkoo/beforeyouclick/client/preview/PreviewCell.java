package com.cukkoo.beforeyouclick.client.preview;

import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;

public record PreviewCell(
        BlockPos pos,
        PreviewCategory category,
        BlockState originalState,
        FluidPreviewData fluidData,
        ExplosionCellData explosionData
) {
    public PreviewCell(BlockPos pos, PreviewCategory category, BlockState originalState) {
        this(pos, category, originalState, null, null);
    }

    public PreviewCell(BlockPos pos, PreviewCategory category, BlockState originalState,
                       FluidPreviewData fluidData) {
        this(pos, category, originalState, fluidData, null);
    }
}
