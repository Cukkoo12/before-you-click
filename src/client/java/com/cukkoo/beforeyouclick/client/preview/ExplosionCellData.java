package com.cukkoo.beforeyouclick.client.preview;

public record ExplosionCellData(int firstWave, int hitCount, boolean definite) {
    public ExplosionCellData {
        firstWave = Math.max(1, firstWave);
        hitCount = Math.max(1, Math.min(4, hitCount));
    }
}
