package com.cukkoo.beforeyouclick.client.render;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class PreviewRenderPassesTest {
    @Test
    void fillConsumerAlwaysFinishesBeforeLineConsumerIsRequested() {
        assertEquals(List.of(
                        PreviewRenderPasses.Pass.FILL,
                        PreviewRenderPasses.Pass.LINES),
                PreviewRenderPasses.plan(true, true, true));
        assertEquals(List.of(PreviewRenderPasses.Pass.LINES),
                PreviewRenderPasses.plan(false, false, true));
    }
}
