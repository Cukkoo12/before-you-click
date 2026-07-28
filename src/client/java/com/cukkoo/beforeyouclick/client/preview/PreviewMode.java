package com.cukkoo.beforeyouclick.client.preview;

public enum PreviewMode {
    NONE("hud.beforeyouclick.mode.none"),
    BREAK("hud.beforeyouclick.mode.break"),
    LIQUID("hud.beforeyouclick.mode.liquid"),
    EXPLOSION("hud.beforeyouclick.mode.explosion");

    private final String translationKey;

    PreviewMode(String translationKey) {
        this.translationKey = translationKey;
    }

    public String translationKey() {
        return translationKey;
    }
}
