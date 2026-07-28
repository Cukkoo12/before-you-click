package com.cukkoo.beforeyouclick.client.preview;

import com.cukkoo.beforeyouclick.client.config.BycConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.hit.HitResult;

public interface OutcomeProvider {
    boolean supports(MinecraftClient client, HitResult hitResult, BycConfig config);

    PreviewResult preview(MinecraftClient client, HitResult hitResult, BycConfig config);
}
