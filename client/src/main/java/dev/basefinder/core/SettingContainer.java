package dev.basefinder.core;

/** Base class holding a module's settings list. */
public abstract class SettingContainer {
    private final String id;
    protected final java.util.List<Setting<?>> settings = new java.util.ArrayList<>();

    protected SettingContainer(String id) { this.id = id; }

    public String getId() { return id; }
    public java.util.List<Setting<?>> getSettings() { return settings; }

    protected <T extends Setting<?>> T add(T setting) {
        settings.add(setting);
        return setting;
    }

    public Setting<?> find(String name) {
        for (Setting<?> s : settings) if (s.getName().equalsIgnoreCase(name)) return s;
        return null;
    }
}
