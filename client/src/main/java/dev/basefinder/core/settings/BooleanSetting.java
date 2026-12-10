package dev.basefinder.core.settings;

import dev.basefinder.core.Setting;

/** Boolean toggle setting. */
public class BooleanSetting extends Setting<Boolean> {
    public BooleanSetting(String name, String description, boolean def) {
        super(name, description, def);
    }

    @Override public String encode() { return value.toString(); }

    @Override public void decode(String s) {
        if ("true".equalsIgnoreCase(s) || "1".equals(s)) value = true;
        else if ("false".equalsIgnoreCase(s) || "0".equals(s)) value = false;
        // invalid -> keep current
    }
}
