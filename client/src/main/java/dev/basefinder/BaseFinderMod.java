package dev.basefinder;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

/**
 * Client entrypoint for Base Finder.
 * Toggle key: B
 */
public class BaseFinderMod implements ClientModInitializer {
    private static final int TOGGLE_KEY = GLFW.GLFW_KEY_B;
    private static boolean wasPressed = false;

    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.getWindow() == null) return;

            boolean pressed = InputUtil.isKeyPressed(client.getWindow().getHandle(), TOGGLE_KEY);
            if (pressed && !wasPressed && client.currentScreen == null) {
                BaseFinder.toggle();
            }
            wasPressed = pressed;

            BaseFinder.tick(client);
        });

        WorldRenderEvents.AFTER_ENTITIES.register(BaseFinder::onWorldRender);
        HudRenderCallback.EVENT.register((drawContext, tickCounter) -> BaseFinder.onHudRender(drawContext));
    }
}
