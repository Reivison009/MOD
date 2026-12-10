package dev.basefinder.core;

import java.util.ArrayList;
import java.util.List;

/** Registry of all modules with lookup helpers. */
public final class ModuleManager {
    private static ModuleManager instance;
    public static ModuleManager get() { return instance; }

    private final List<Module> modules = new ArrayList<>();

    private ModuleManager() {}

    public static void init() { instance = new ModuleManager(); }

    public void register(Module module) { modules.add(module); }

    public List<Module> getModules() { return modules; }

    public List<Module> byCategory(Category c) {
        List<Module> out = new ArrayList<>();
        for (Module m : modules) if (m.getCategory() == c) out.add(m);
        return out;
    }

    public List<Module> enabledModules() {
        List<Module> out = new ArrayList<>();
        for (Module m : modules) if (m.isEnabled()) out.add(m);
        return out;
    }

    public Module byName(String name) {
        for (Module m : modules) if (m.getModuleName().equalsIgnoreCase(name)) return m;
        return null;
    }

    @SuppressWarnings("unchecked")
    public <T extends Module> T get(Class<T> type) {
        for (Module m : modules) if (type.isInstance(m)) return (T) m;
        return null;
    }

    public boolean anyEnabled(Class<? extends Module>... types) {
        for (Class<? extends Module> t : types) {
            Module m = get(t);
            if (m != null && m.isEnabled()) return true;
        }
        return false;
    }
}
