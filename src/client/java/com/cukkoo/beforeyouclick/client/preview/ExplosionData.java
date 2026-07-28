package com.cukkoo.beforeyouclick.client.preview;

import net.minecraft.util.math.Vec3d;

import java.util.List;

public record ExplosionData(
        Vec3d center,
        float radius,
        String sourceTranslationKey,
        String riskTranslationKey,
        List<ExplosionWaveData> events,
        int waves,
        boolean partialChain,
        ExplosionLimitReason limitReason,
        boolean calculating,
        int queuedEvents,
        long revision
) {
    public ExplosionData {
        events = List.copyOf(events);
    }
}
