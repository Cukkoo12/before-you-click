package com.cukkoo.beforeyouclick.client.config;

import com.cukkoo.beforeyouclick.BeforeYouClick;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

public final class BycConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path PATH = FabricLoader.getInstance().getConfigDir().resolve("beforeyouclick.json");

    public boolean toggleMode = false;
    public boolean enableBreakPreview = true;
    public boolean enableLiquidPreview = true;
    public boolean enableExplosionPreview = true;
    public boolean showHud = true;
    public boolean renderFill = true;
    public boolean renderOutlines = true;
    public boolean animate = true;
    public boolean previewTntWithoutIgniter = false;
    public boolean showExplosionAffectedBlocks = true;
    public boolean showExplosionSphere = true;

    public int recomputeEveryTicks = 2;
    public int maxBreakPositions = 128;
    public int maxLiquidPositions = 192;
    public int maxExplosionBlocks = 256;
    public int maxExplosionEvents = 64;
    public int maxExplosionWaves = 8;
    public int maxExplosionEventsPerRefresh = 2;
    public int maxBreakDistance = 16;
    public int maxBreakDepth = 32;
    public int maxLiquidDistance = 14;
    public int maxLiquidVerticalDrop = 18;

    public static BycConfig load() {
        try {
            Files.createDirectories(PATH.getParent());
            if (Files.exists(PATH)) {
                try (Reader reader = Files.newBufferedReader(PATH)) {
                    BycConfig config = GSON.fromJson(reader, BycConfig.class);
                    if (config != null) {
                        config.sanitize();
                        return config;
                    }
                }
            }
        } catch (Exception exception) {
            BeforeYouClick.LOGGER.warn("Could not read config {}, using defaults.", PATH, exception);
        }

        BycConfig config = new BycConfig();
        config.save();
        return config;
    }

    public void save() {
        sanitize();
        try {
            Files.createDirectories(PATH.getParent());
            try (Writer writer = Files.newBufferedWriter(PATH)) {
                GSON.toJson(this, writer);
            }
        } catch (IOException exception) {
            BeforeYouClick.LOGGER.warn("Could not save config {}.", PATH, exception);
        }
    }

    private void sanitize() {
        recomputeEveryTicks = clamp(recomputeEveryTicks, 1, 20);
        maxBreakPositions = clamp(maxBreakPositions, 16, 1024);
        maxLiquidPositions = clamp(maxLiquidPositions, 16, 2048);
        maxExplosionBlocks = clamp(maxExplosionBlocks, 16, 2048);
        maxExplosionEvents = clamp(maxExplosionEvents, 1, 64);
        maxExplosionWaves = clamp(maxExplosionWaves, 1, 8);
        maxExplosionEventsPerRefresh = clamp(maxExplosionEventsPerRefresh, 1, 8);
        maxBreakDistance = clamp(maxBreakDistance, 4, 64);
        maxBreakDepth = clamp(maxBreakDepth, 4, 128);
        maxLiquidDistance = clamp(maxLiquidDistance, 4, 48);
        maxLiquidVerticalDrop = clamp(maxLiquidVerticalDrop, 4, 64);
    }

    private static int clamp(int value, int minimum, int maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }
}
