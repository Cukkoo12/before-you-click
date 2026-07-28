package com.cukkoo.beforeyouclick.client.render;

import com.cukkoo.beforeyouclick.client.preview.PreviewCategory;
import com.cukkoo.beforeyouclick.client.preview.PreviewResult;

record ExplosionRenderSnapshot(
        long revision,
        int definiteBlocks,
        int possibleBlocks,
        int waveEvents
) {
    static ExplosionRenderSnapshot from(PreviewResult result) {
        var explosion = result.explosionData().orElse(null);
        if (explosion == null) {
            return new ExplosionRenderSnapshot(result.revision(), 0, 0, 0);
        }
        if (explosion.revision() != result.revision()) {
            throw new IllegalStateException("Explosion and block geometry revisions differ");
        }
        return new ExplosionRenderSnapshot(
                result.revision(),
                result.count(PreviewCategory.EXPLOSION_DEFINITE),
                result.count(PreviewCategory.EXPLOSION_POSSIBLE),
                explosion.events().size()
        );
    }

    int affectedBlocks() {
        return definiteBlocks + possibleBlocks;
    }
}
