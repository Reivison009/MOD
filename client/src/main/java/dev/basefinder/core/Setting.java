package dev.basefinder.core;

/** Generic typed setting with serialization support. */
public abstract class Setting<T> {
    private final String name;
    private final String description;
    protected T value;
    protected final T defaultValue;
    private java.util.function.BooleanSupplier visibility = () -> true;

    protected Setting(String name, String description, T def) {
        this.name = name;
        this.description = description;
        this.value = def;
        this.defaultValue = def;
    }

    public String getName() { return name; }
    public String getDescription() { return description; }
    public T get() { return value; }
    public T getDefault() { return defaultValue; }
    public void set(T v) { this.value = v; }
    public void reset() { this.value = defaultValue; }
    public boolean visible() { return visibility.getAsBoolean(); }
    public Setting<T> shownWhen(java.util.function.BooleanSupplier sup) {
        this.visibility = sup; return this;
    }

    /** Serialize value to string for config file. */
    public abstract String encode();

    /** Parse value from string; invalid input keeps default. */
    public abstract void decode(String s);
}
