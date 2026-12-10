package dev.basefinder.core;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Persistent enemies list + detection history. Target selection prioritizes enemies. */
public final class EnemyManager {
    private static EnemyManager instance;
    public static EnemyManager get() { return instance; }

    private final Set<String> names = new LinkedHashSet<>();
    private final Deque<String> history = new ArrayDeque<>(); // "name|timestamp"

    private EnemyManager() {}

    public static void init() { instance = new EnemyManager(); }

    public boolean isEnemy(String name) {
        if (name == null) return false;
        String n = name.toLowerCase(Locale.ROOT);
        for (String e : names) if (e.equalsIgnoreCase(n)) return true;
        return false;
    }

    public boolean add(String name) {
        name = name.trim();
        if (name.isEmpty() || name.length() > 16) return false;
        boolean added = names.add(name.toLowerCase(Locale.ROOT));
        save();
        return added;
    }

    public boolean remove(String name) {
        boolean r = names.remove(name.toLowerCase(Locale.ROOT));
        save();
        return r;
    }

    public List<String> list() { return new ArrayList<>(names); }

    public void recordSighting(String name) {
        history.addFirst(name + "|" + System.currentTimeMillis());
        while (history.size() > 50) history.removeLast();
        save();
    }

    /** Returns recent sightings as "name|epochMillis". */
    public List<String> getHistory() { return new ArrayList<>(history); }

    private void save() {
        if (dev.basefinder.config.ConfigManager.get() != null)
            dev.basefinder.config.ConfigManager.get().requestSave();
    }

    public void loadFrom(List<String> list) {
        names.clear();
        for (String s : list) {
            String t = s.trim().toLowerCase(Locale.ROOT);
            if (!t.isEmpty() && t.length() <= 16) names.add(t);
        }
    }

    public void loadHistory(List<String> list) {
        history.clear();
        for (String s : list) history.add(s);
    }
}
