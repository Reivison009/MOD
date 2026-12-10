package dev.basefinder.core.settings;

import dev.basefinder.core.Setting;

/** ARGB color setting (stored as int, encoded as hex). */
public class ColorSetting extends Setting<Integer> {
    public ColorSetting(String name, String description, int argb) {
        super(name, description, argb);
    }

    public int rgb() { return value & 0xFFFFFF; }
    public int alpha() { return (value >>> 24) & 0xFF; }
    public float redF() { return ((value >> 16) & 0xFF) / 255f; }
    public float greenF() { return ((value >> 8) & 0xFF) / 255f; }
    public float blueF() { return (value & 0xFF) / 255f; }
    public float alphaF() { return ((value >>> 24) & 0xFF) / 255f; }

    public void setRGB(int rgb) { value = (value & 0xFF000000) | (rgb & 0xFFFFFF); }
    public void setAlpha(int a) { value = ((a & 0xFF) << 24) | (value & 0xFFFFFF); }
    public void withAlpha(float a) { value = (((int)(Math.max(0, Math.min(1, a)) * 255)) << 24) | (value & 0xFFFFFF); }

    /** Blend this color's RGB with a fade factor for hover states. */
    public int faded(float factor) {
        int r = (value >> 16) & 0xFF, g = (value >> 8) & 0xFF, b = value & 0xFF;
        r = (int) (r * factor); g = (int) (g * factor); b = (int) (b * factor);
        return (value & 0xFF000000) | (r << 16) | (g << 8) | b;
    }

    @Override public String encode() { return Integer.toHexString(value); }

    @Override public void decode(String s) {
        try { value = (int) Long.parseLong(s, 16); }
        catch (NumberFormatException e) { value = defaultValue; }
    }
}
