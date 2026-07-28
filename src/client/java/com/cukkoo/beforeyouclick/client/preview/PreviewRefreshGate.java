package com.cukkoo.beforeyouclick.client.preview;

final class PreviewRefreshGate {
    private int lastContextHash;
    private int ticksRemaining;
    private boolean initialized;

    boolean shouldRefresh(int contextHash, int interval) {
        if (!initialized || contextHash != lastContextHash) {
            initialized = true;
            lastContextHash = contextHash;
            ticksRemaining = Math.max(1, interval) - 1;
            return true;
        }
        if (ticksRemaining-- <= 0) {
            ticksRemaining = Math.max(1, interval) - 1;
            return true;
        }
        return false;
    }

    void clear() {
        initialized = false;
        lastContextHash = 0;
        ticksRemaining = 0;
    }
}
