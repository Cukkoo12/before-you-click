package com.cukkoo.beforeyouclick.client.render;

import java.util.ArrayList;
import java.util.List;

final class PreviewRenderPasses {
    private PreviewRenderPasses() {}

    static List<Pass> plan(boolean fill, boolean outlines, boolean sphere) {
        List<Pass> passes = new ArrayList<>(2);
        if (fill) passes.add(Pass.FILL);
        if (outlines || sphere) passes.add(Pass.LINES);
        return List.copyOf(passes);
    }

    enum Pass { FILL, LINES }
}
