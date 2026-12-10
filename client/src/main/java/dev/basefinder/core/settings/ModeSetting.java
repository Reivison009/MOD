package dev.basefinder.core.settings;

import dev.basefinder.core.Setting;

/** Enum dropdown setting. */
public class ModeSetting extends Setting<String> {
    private final String[] modes;

    public ModeSetting(String name, String description, String def, String... modes) {
        super(name, description, def);
        this.modes = modes;
    }

    public String[] modes() { return modes; }

    public boolean is(String mode) { return value.equalsIgnoreCase(mode); }

    public void cycle(boolean backwards) {
        int idx = indexOf(value);
        idx = (idx + (backwards ? modes.length - 1 : 1)) % modes.length;
        value = modes[idx];
    }

    private int indexOf(String m) {
        for (int i = 0; i < modes.length; i++) if (modes[i].equalsIgnoreCase(m)) return i;
        return 0;
    }

    public void select(String mode) {
        for (String s : modes) if (s.equalsIgnoreCase(mode)) { value = s; return; }
    }

    @Override public String encode() { return value; }

    @Override public void decode(String s) { select(s); }
}
