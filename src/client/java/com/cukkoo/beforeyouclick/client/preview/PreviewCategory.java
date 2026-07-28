package com.cukkoo.beforeyouclick.client.preview;

public enum PreviewCategory {
    TARGET(100, 0.72f, 0.08f, 0.08f, 0.22f),
    DIRECT(90, 1.00f, 0.18f, 0.12f, 0.18f),
    FALLING(85, 1.00f, 0.63f, 0.10f, 0.17f),
    CHAIN(80, 1.00f, 0.36f, 0.08f, 0.15f),

    LIQUID_SOURCE(100, 0.12f, 0.62f, 1.00f, 0.22f),
    LIQUID_FLOW(80, 0.12f, 0.48f, 1.00f, 0.13f),
    LIQUID_POSSIBLE(75, 0.42f, 0.72f, 1.00f, 0.075f),
    LIQUID_DROP(85, 0.10f, 0.78f, 1.00f, 0.15f),
    LIQUID_REACTION(110, 0.70f, 0.22f, 0.95f, 0.20f),
    LIQUID_REACTION_POSSIBLE(105, 0.82f, 0.52f, 0.95f, 0.10f),
    LIQUID_BLOCKED(95, 0.92f, 0.16f, 0.16f, 0.18f),

    EXPLOSION_HIGH(95, 1.00f, 0.05f, 0.03f, 0.18f),
    EXPLOSION_MEDIUM(80, 1.00f, 0.35f, 0.04f, 0.13f),
    EXPLOSION_LOW(70, 1.00f, 0.78f, 0.08f, 0.09f),
    EXPLOSION_DEFINITE(95, 1.00f, 0.08f, 0.03f, 0.18f),
    EXPLOSION_POSSIBLE(75, 1.00f, 0.72f, 0.08f, 0.09f);

    private final int priority;
    private final float red;
    private final float green;
    private final float blue;
    private final float fillAlpha;

    PreviewCategory(int priority, float red, float green, float blue, float fillAlpha) {
        this.priority = priority;
        this.red = red;
        this.green = green;
        this.blue = blue;
        this.fillAlpha = fillAlpha;
    }

    public int priority() {
        return priority;
    }

    public float red() {
        return red;
    }

    public float green() {
        return green;
    }

    public float blue() {
        return blue;
    }

    public float fillAlpha() {
        return fillAlpha;
    }
}
