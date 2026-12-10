package dev.basefinder.core.settings;

import dev.basefinder.core.Setting;

/** Free-text string setting. */
public class StringSetting extends Setting<String> {
    public StringSetting(String name, String description, String def) {
        super(name, description, def);
    }

    @Override public String encode() {
        // escape pipes/newlines so the simple line format survives
        return value.replace("\\", "\\\\").replace("|", "\\p").replace("\n", "\\n");
    }

    @Override public void decode(String s) {
        value = s.replace("\\n", "\n").replace("\\p", "|").replace("\\\\", "\\");
    }
}
