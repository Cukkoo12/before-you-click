package com.cukkoo.beforeyouclick.client.render;

import com.cukkoo.beforeyouclick.client.config.BycConfig;
import com.cukkoo.beforeyouclick.client.preview.ExplosionData;
import com.cukkoo.beforeyouclick.client.preview.PreviewCategory;
import com.cukkoo.beforeyouclick.client.preview.PreviewController;
import com.cukkoo.beforeyouclick.client.preview.PreviewMode;
import com.cukkoo.beforeyouclick.client.preview.PreviewResult;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

public final class PreviewHudRenderer {
    private PreviewHudRenderer() {
    }

    public static void render(
            DrawContext drawContext,
            RenderTickCounter tickCounter,
            PreviewController controller,
            BycConfig config
    ) {
        MinecraftClient client = MinecraftClient.getInstance();
        PreviewResult result = controller.result();
        if (!config.showHud
                || result.isEmpty()
                || client.options.hudHidden
                || client.player == null) {
            return;
        }

        List<Text> lines = new ArrayList<>();
        lines.add(Text.literal("Before You Click").styled(style -> style.withBold(true)));
        lines.add(Text.translatable(result.mode().translationKey()));

        if (result.mode() == PreviewMode.BREAK) {
            lines.add(Text.translatable(
                    "hud.beforeyouclick.break_counts",
                    result.count(PreviewCategory.DIRECT),
                    result.count(PreviewCategory.CHAIN),
                    result.count(PreviewCategory.FALLING)
            ));
        } else if (result.mode() == PreviewMode.LIQUID) {
            lines.add(Text.translatable(
                    "hud.beforeyouclick.liquid_counts",
                    result.count(PreviewCategory.LIQUID_FLOW),
                    result.count(PreviewCategory.LIQUID_POSSIBLE),
                    result.count(PreviewCategory.LIQUID_DROP),
                    result.count(PreviewCategory.LIQUID_REACTION)
                            + result.count(PreviewCategory.LIQUID_REACTION_POSSIBLE)
            ));
        } else if (result.mode() == PreviewMode.EXPLOSION) {
            ExplosionData data = result.explosionData().orElse(null);
            if (data != null) {
                if (data.events().size() > 1) {
                    lines.set(1, Text.translatable("hud.beforeyouclick.explosion_chain"));
                    lines.add(Text.translatable(
                            "hud.beforeyouclick.explosion_chain_summary",
                            data.events().size(),
                            data.waves()
                    ));
                    int detailedWaves = Math.min(3, data.waves());
                    for (int wave = 1; wave <= detailedWaves; wave++) {
                        int waveNumber = wave;
                        long count = data.events().stream()
                                .filter(event -> event.wave() == waveNumber)
                                .count();
                        lines.add(Text.translatable(
                                "hud.beforeyouclick.explosion_wave",
                                wave,
                                count
                        ));
                    }
                    if (data.waves() > detailedWaves) {
                        lines.add(Text.translatable(
                                "hud.beforeyouclick.explosion_more_waves",
                                data.waves() - detailedWaves
                        ));
                    }
                }
                lines.add(Text.translatable(data.sourceTranslationKey()));
                lines.add(Text.translatable(
                        "hud.beforeyouclick.explosion_radius",
                        String.format("%.1f", data.radius())
                ));
                lines.add(Text.translatable(
                        "hud.beforeyouclick.explosion_counts",
                        result.count(PreviewCategory.EXPLOSION_DEFINITE),
                        result.count(PreviewCategory.EXPLOSION_POSSIBLE)
                ));
                lines.add(Text.translatable(data.riskTranslationKey()));
                if (data.calculating()) {
                    lines.add(Text.translatable(
                            "hud.beforeyouclick.explosion_chain_progress",
                            data.events().size(),
                            data.events().size() + data.queuedEvents()
                    ));
                } else if (data.partialChain()) {
                    lines.add(Text.translatable(
                            "hud.beforeyouclick.explosion_chain_partial_detail",
                            data.events().size(),
                            Text.translatable(switch (data.limitReason()) {
                                case EVENT_LIMIT -> "hud.beforeyouclick.explosion_limit.events";
                                case WAVE_LIMIT -> "hud.beforeyouclick.explosion_limit.waves";
                                case NONE -> "hud.beforeyouclick.explosion_limit.unknown";
                            })
                    ));
                }
            }
        }

        result.noteTranslationKey().ifPresent(key -> lines.add(Text.translatable(key)));
        if (result.limited()) {
            lines.add(Text.translatable("hud.beforeyouclick.limit"));
        }

        int x = 8;
        int y = Math.max(8, client.getWindow().getScaledHeight() - 10 - lines.size() * 11);
        int width = 0;
        for (Text line : lines) {
            width = Math.max(width, client.textRenderer.getWidth(line));
        }

        drawContext.fill(x - 4, y - 4, x + width + 5, y + lines.size() * 11 + 3, 0x78000000);
        drawContext.fill(x - 4, y - 4, x - 2, y + lines.size() * 11 + 3, 0xFFE94A35);

        for (int index = 0; index < lines.size(); index++) {
            int color = index == 0 ? 0xFFFFFFFF : 0xFFE6E6E6;
            drawContext.drawTextWithShadow(
                    client.textRenderer,
                    lines.get(index),
                    x,
                    y + index * 11,
                    color
            );
        }
    }
}
