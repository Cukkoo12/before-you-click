package com.cukkoo.beforeyouclick.client.preview;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class PreviewRefreshGateTest {
    @Test
    void targetChangesRefreshImmediatelyAndClearDropsCachedContext() {
        PreviewRefreshGate gate = new PreviewRefreshGate();
        assertTrue(gate.shouldRefresh(10, 8));
        assertFalse(gate.shouldRefresh(10, 8));
        assertTrue(gate.shouldRefresh(11, 8));
        assertFalse(gate.shouldRefresh(11, 8));
        gate.clear();
        assertTrue(gate.shouldRefresh(11, 8));
    }
}
