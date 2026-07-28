package com.cukkoo.beforeyouclick.client;

import com.cukkoo.beforeyouclick.BeforeYouClick;
import com.cukkoo.beforeyouclick.client.config.BycConfig;
import com.cukkoo.beforeyouclick.client.preview.PreviewController;
import com.cukkoo.beforeyouclick.client.render.PreviewHudRenderer;
import com.cukkoo.beforeyouclick.client.render.PreviewRenderer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

public final class BeforeYouClickClient implements ClientModInitializer {
    private static KeyBinding previewKey;
    private static PreviewController controller;

    @Override
    public void onInitializeClient() {
        BycConfig config = BycConfig.load();
        previewKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.beforeyouclick.preview",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_LEFT_ALT,
                "key.categories.beforeyouclick"
        ));

        controller = new PreviewController(previewKey, config);
        ClientTickEvents.END_CLIENT_TICK.register(controller::tick);
        PreviewRenderer.register(controller, config);
        HudRenderCallback.EVENT.register((drawContext, tickCounter) ->
                PreviewHudRenderer.render(drawContext, tickCounter, controller, config));

        BeforeYouClick.LOGGER.info("Before You Click initialized (client-side).");
    }
}
