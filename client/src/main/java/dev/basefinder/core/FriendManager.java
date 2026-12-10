package dev.basefinder.core;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.player.PlayerEntity;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Persistent friends list. Combat modules skip friends by default. */
public final class FriendManager {
    private static FriendManager instance;
    public static FriendManager get() { return instance; }

    private final Set<String> names = new LinkedHashSet<>();

    private FriendManager() {}

    public static void init() { instance = new FriendManager(); }

    public boolean isFriend(String name) {
        if (name == null) return false;
        String n = name.toLowerCase(Locale.ROOT);
        for (String f : names) if (f.equalsIgnoreCase(n)) return true;
        return false;
    }

    public boolean isFriend(PlayerEntity p) { return p != null && isFriend(p.getName().getString()); }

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

    /** Filter valid attack targets: excludes friends when configured. */
    public static List<AbstractClientPlayerEntity> visiblePlayers(boolean excludeFriends, boolean excludeSelf) {
        MinecraftClient mc = MinecraftClient.getInstance();
        List<AbstractClientPlayerEntity> out = new ArrayList<>();
        if (mc.world == null) return out;
        for (AbstractClientPlayerEntity p : mc.world.getPlayers()) {
            if (!p.isAlive()) continue;
            if (excludeSelf && p == mc.player) continue;
            if (excludeFriends && instance != null && instance.isFriend(p.getName().getString())) continue;
            out.add(p);
        }
        return out;
    }

    private void save() {
        if (dev.basefinder.config.ConfigManager.get() != null)
            dev.basefinder.config.ConfigManager.get().requestSave();
    }

    // direct load (no re-save)
    public void loadFrom(List<String> list) {
        names.clear();
        for (String s : list) {
            String t = s.trim().toLowerCase(Locale.ROOT);
            if (!t.isEmpty() && t.length() <= 16) names.add(t);
        }
    }
}
