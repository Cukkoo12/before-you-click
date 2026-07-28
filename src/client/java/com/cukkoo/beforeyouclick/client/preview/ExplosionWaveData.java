package com.cukkoo.beforeyouclick.client.preview;

import net.minecraft.util.math.Vec3d;

public record ExplosionWaveData(
        Vec3d center,
        float radius,
        int wave,
        boolean possible,
        boolean estimatedCenter
) {}
