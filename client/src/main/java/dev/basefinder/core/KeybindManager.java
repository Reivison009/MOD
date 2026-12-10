package dev.basefinder.core;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.InputUtil;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Central key handling: module binds, GUI open key, and text input forwarding
 * for screens. Polls key state on client tick (edge detection).
 */
public final class KeybindManager {
    private static KeybindManager instance;
    public static KeybindManager get() { return instance; }

    /** Screen requests a key capture (e.g. bind editing). Next pressed key is delivered. */
    public interface KeyCapture { boolean onKeyPressed(int glfwKey); }

    private int guiKey = org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT_SHIFT;
    private final Set<Integer> pressedLast = new HashSet<>();
    private final Deque<KeyCapture> captures = new ArrayDeque<>();
    private final List<Runnable> globalCallbacks = new ArrayList<>(); // not used currently

    private KeybindManager() {}

    public static void init() {
        instance = new KeybindManager();
        ClientTickEvents.END_CLIENT_TICK.register(instance::tick);
        WorldRenderEvents.START.register(ctx -> {
            // Scroll while no screen: forward to listeners (e.g. Freecam speed)
        });
    }

    public int getGuiKey() { return guiKey; }
    public void setGuiKey(int key) { this.guiKey = key; requestSave(); }

    public void pushCapture(KeyCapture c) { captures.addLast(c); }

    private void requestSave() {
        if (dev.basefinder.config.ConfigManager.get() != null)
            dev.basefinder.config.ConfigManager.get().requestSave();
    }

    private void tick(MinecraftClient mc) {
        if (mc.getWindow() == null) return;
        long win = mc.getWindow().getHandle();
        boolean inGui = mc.currentScreen != null;

        // Deliver captured keys to capture stack top
        if (!captures.isEmpty() && !inGui) {
            // nothing; captures only active while their screen is open
        }

        // Module binds: only when no screen is open
        if (!inGui) {
            for (Module m : ModuleManager.get().getModules()) {
                int bind = m.getBind();
                if (bind <= 0) continue;
                boolean down = InputUtil.isKeyPressed(win, bind);
                if (down && !pressedLast.contains(bind)) m.toggle();
                if (down) pressedLast.add(bind); else pressedLast.remove(bind);
            }
        }

        // GUI toggle
        boolean guiDown = InputUtil.isKeyPressed(win, guiKey);
        if (guiDown && !pressedLast.contains(-1)) {
            pressedLast.add(-1);
            if (mc.currentScreen instanceof dev.basefinder.ui.screen.ClickGUIScreen) {
                mc.setScreen(null);
            } else if (mc.currentScreen == null) {
                mc.setScreen(new dev.basefinder.ui.screen.ClickGUIScreen());
            }
        } else if (!guiDown) {
            pressedLast.remove(-1);
        }
    }

    /** Called from mixin on GLFW key events; returns true if consumed by a capture. */
    public boolean onKeyboardKey(int key, int scancode, int action, int mods) {
        if (action == org.lwjgl.glfw.GLFW.GLFW_PRESS || action == org.lwjgl.glfw.GLFW.GLFW_REPEAT) {
            if (!captures.isEmpty()) {
                KeyCapture top = captures.peekLast();
                // Consume Escape unless capture wants it
                if (key != org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE) {
                    if (top.onKeyPressed(key)) return true;
                }
            }
        }
        return false;
    }
}
