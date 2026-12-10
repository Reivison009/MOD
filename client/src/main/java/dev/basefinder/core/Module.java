package dev.basefinder.core;

import net.minecraft.client.MinecraftClient;

/**
 * Base class for all modules. Handles enable/disable, keybind, tick callback,
 * description (tooltip) and favorite state. Settings live in SettingContainer.
 */
public abstract class Module extends SettingContainer {
    protected static final MinecraftClient mc = MinecraftClient.getInstance();

    private final String name;
    private final Category category;
    private final String description;
    private boolean enabled;
    private boolean favorite;
    private int bind = 0; // GLFW key, 0 = unbound
    private long lastStateChange = System.currentTimeMillis();
    private long lastUsed = 0L;

    protected Module(String name, Category category, String description) {
        super(name);
        this.name = name;
        this.category = category;
        this.description = description;
    }

    public String getModuleName() { return name; }
    public Category getCategory() { return category; }
    public String getDescription() { return description; }
    public boolean isEnabled() { return enabled; }
    public boolean isFavorite() { return favorite; }
    public void setFavorite(boolean f) { this.favorite = f; }
    public int getBind() { return bind; }
    public void setBind(int bind) { this.bind = bind; }
    public long getLastStateChange() { return lastStateChange; }
    public long getLastUsed() { return lastUsed; }
    public void touch() { this.lastUsed = System.currentTimeMillis(); }

    public void toggle() { setEnabled(!enabled); }

    public void setEnabled(boolean state) {
        if (this.enabled == state) return;
        this.enabled = state;
        this.lastStateChange = System.currentTimeMillis();
        this.lastUsed = this.lastStateChange;
        try {
            if (state) onEnable(); else onDisable();
        } catch (Throwable t) {
            dev.basefinder.BaseFinderClient.LOGGER
                    .warn("Module {} state change failed: {}", name, t.toString());
        }
        NotificationManager.get().info(name, name + " " + (state ? "enabled" : "disabled"));
        if (dev.basefinder.config.ConfigManager.get() != null) {
            dev.basefinder.config.ConfigManager.get().requestSave();
        }
    }

    /** Called on client tick while enabled (main thread). */
    public void onTick() {}
    protected void onEnable() {}
    protected void onDisable() {}

    /** Safe checks. */
    protected boolean inGame() { return mc.player != null && mc.world != null; }
}
