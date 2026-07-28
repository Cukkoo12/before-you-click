package com.cukkoo.beforeyouclick.client.preview;

import com.cukkoo.beforeyouclick.BeforeYouClick;
import com.cukkoo.beforeyouclick.client.config.BycConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.registry.Registries;

import java.util.List;
import java.util.Objects;

public final class PreviewController {
    private final KeyBinding previewKey;
    private final BycConfig config;
    private final List<OutcomeProvider> providers;

    private PreviewResult result = PreviewResult.empty();
    private boolean toggled;
    private final PreviewRefreshGate refreshGate = new PreviewRefreshGate();

    public PreviewController(KeyBinding previewKey, BycConfig config) {
        this.previewKey = previewKey;
        this.config = config;
        this.providers = List.of(
                new LiquidOutcomeProvider(),
                new ExplosionOutcomeProvider(),
                new BreakOutcomeProvider()
        );
    }

    public void tick(MinecraftClient client) {
        if (client.world == null || client.player == null || client.currentScreen != null) {
            clear();
            toggled = false;
            return;
        }

        if (config.toggleMode) {
            while (previewKey.wasPressed()) {
                toggled = !toggled;
            }
        }

        boolean active = config.toggleMode ? toggled : previewKey.isPressed();
        if (!active) {
            clear();
            return;
        }

        HitResult hitResult = client.crosshairTarget;
        if (hitResult == null || hitResult.getType() == HitResult.Type.MISS) {
            result = PreviewResult.empty();
            return;
        }
        int refreshInterval = result.explosionData()
                .filter(ExplosionData::calculating)
                .isPresent() ? 1 : config.recomputeEveryTicks;
        if (!refreshGate.shouldRefresh(contextHash(client, hitResult), refreshInterval)) {
            return;
        }

        PreviewActionResolver.Action action = PreviewActionResolver.resolve(client, hitResult, config);
        for (OutcomeProvider provider : providers) {
            if (!action.allows(provider)) {
                continue;
            }
            try {
                if (provider.supports(client, hitResult, config)) {
                    result = provider.preview(client, hitResult, config);
                    return;
                }
            } catch (RuntimeException | LinkageError exception) {
                BeforeYouClick.LOGGER.debug(
                        "Preview provider {} failed safely.",
                        provider.getClass().getSimpleName(),
                        exception
                );
            }
        }

        result = PreviewResult.empty();
    }

    public PreviewResult result() {
        return result;
    }

    public boolean active() {
        return !result.isEmpty();
    }

    public void clear() {
        result = PreviewResult.empty();
        refreshGate.clear();
        for (OutcomeProvider provider : providers) {
            if (provider instanceof ExplosionOutcomeProvider explosion) {
                explosion.clearCache();
            }
        }
    }

    private static int contextHash(MinecraftClient client, HitResult hit) {
        Object target = hit instanceof BlockHitResult blockHit
                ? List.of(blockHit.getBlockPos(),
                client.world.getBlockState(blockHit.getBlockPos()))
                : hit instanceof EntityHitResult entityHit
                ? List.of(entityHit.getEntity().getId(), entityHit.getEntity().getBlockPos())
                : hit.getType();
        var main = client.player.getMainHandStack();
        var off = client.player.getOffHandStack();
        return Objects.hash(
                target,
                Registries.ITEM.getRawId(main.getItem()), main.getComponents(), main.getCount(),
                Registries.ITEM.getRawId(off.getItem()), off.getComponents(), off.getCount()
        );
    }
}
