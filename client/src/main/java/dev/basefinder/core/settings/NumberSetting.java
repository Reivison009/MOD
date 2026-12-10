package dev.basefinder.core.settings;

import dev.basefinder.core.Setting;

/** Double slider setting with min/max clamping and step. */
public class NumberSetting extends Setting<Double> {
    private final double min, max, step;

    public NumberSetting(String name, String description, double def, double min, double max, double step) {
        super(name, description, def);
        this.min = min; this.max = max; this.step = step;
    }

    public double getFloat() { return value; }
    public float getF() { return value.floatValue(); }
    public int getInt() { return (int) Math.round(value); }
    public double min() { return min; }
    public double max() { return max; }
    public double step() { return step; }

    public void setDouble(double v) {
        double c = Math.max(min, Math.min(max, v));
        // snap to step
        double snapped = Math.round((c - min) / step) * step + min;
        value = Math.max(min, Math.min(max, snapped));
    }

    @Override public String encode() { return value.toString(); }

    @Override public void decode(String s) {
        try { setDouble(Double.parseDouble(s)); }
        catch (NumberFormatException ignored) { value = defaultValue; }
    }
}
