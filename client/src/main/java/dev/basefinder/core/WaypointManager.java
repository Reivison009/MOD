package dev.basefinder.core;

import net.minecraft.util.math.BlockPos;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Waypoint system: named positions with colors, favorites and dimension info.
 * Persisted through ConfigManager. Import/export handled there as well.
 */
public final class WaypointManager {
    private static WaypointManager instance;
    public static WaypointManager get() { return instance; }

    public static final class Waypoint {
        public String name;
        public int x, y, z;
        public int color;      // ARGB
        public boolean favorite;
        public boolean visible = true;
        public String dimension; // e.g. "minecraft:overworld"
        public long created = System.currentTimeMillis();
        public String source = "manual"; // manual | basefinder | region

        public Waypoint(String name, int x, int y, int z, int color, String dimension) {
            this.name = name; this.x = x; this.y = y; this.z = z;
            this.color = color; this.dimension = dimension;
        }

        public BlockPos pos() { return new BlockPos(x, y, z); }

        public double distanceTo(net.minecraft.util.math.Vec3d from) {
            return Math.sqrt(from.squaredDistanceTo(x + 0.5, y + 0.5, z + 0.5));
        }

        public String encode() {
            return String.join(";", name, Integer.toString(x), Integer.toString(y),
                    Integer.toString(z), Integer.toHexString(color),
                    favorite ? "1" : "0", visible ? "1" : "0",
                    dimension == null ? "" : dimension, Long.toString(created), source);
        }

        public static Waypoint decode(String s) {
            String[] p = s.split(";", -1);
            if (p.length < 8) return null;
            try {
                Waypoint w = new Waypoint(p[0], Integer.parseInt(p[1]), Integer.parseInt(p[2]),
                        Integer.parseInt(p[3]), (int) Long.parseLong(p[4], 16), p[7]);
                w.favorite = "1".equals(p[5]);
                w.visible = !"0".equals(p[6]);
                if (p.length > 8) w.created = Long.parseLong(p[8]);
                if (p.length > 9) w.source = p[9];
                return w;
            } catch (Exception e) { return null; }
        }
    }

    private final Map<String, Waypoint> waypoints = new LinkedHashMap<>();
    private final Deque<String> log = new ArrayDeque<>();

    private WaypointManager() {}

    public static void init() { instance = new WaypointManager(); }

    public List<Waypoint> all() {
        List<Waypoint> l = new ArrayList<>(waypoints.values());
        l.sort(Comparator.comparingLong(w -> -w.created));
        return l;
    }

    public List<Waypoint> visible() {
        List<Waypoint> l = new ArrayList<>();
        for (Waypoint w : waypoints.values()) if (w.visible) l.add(w);
        return l;
    }

    public Waypoint byName(String name) { return waypoints.get(key(name)); }

    public boolean add(Waypoint w) {
        if (w == null || w.name == null || w.name.isBlank()) return false;
        if (waypoints.containsKey(key(w.name))) return false;
        waypoints.put(key(w.name), w);
        log.addFirst(w.name + "|" + w.x + "," + w.y + "," + w.z + "|" + System.currentTimeMillis());
        while (log.size() > 100) log.removeLast();
        NotificationManager.get().waypoint("Waypoint", "'" + w.name + "' added (" + w.x + ", " + w.y + ", " + w.z + ")");
        save();
        return true;
    }

    public boolean addUnique(String name, BlockPos pos, int color, String dimension, String source) {
        String n = name;
        int i = 1;
        while (waypoints.containsKey(key(n))) n = name + " (" + (i++) + ")";
        return add(new Waypoint(n, pos.getX(), pos.getY(), pos.getZ(), color, dimension));
    }

    public boolean rename(String oldName, String newName) {
        Waypoint w = waypoints.remove(key(oldName));
        if (w == null || newName == null || newName.isBlank()) return false;
        if (waypoints.containsKey(key(newName))) { waypoints.put(key(oldName), w); return false; }
        w.name = newName;
        waypoints.put(key(newName), w);
        save();
        return true;
    }

    public void remove(String name) {
        if (waypoints.remove(key(name)) != null) save();
    }

    public List<String> getLog() { return new ArrayList<>(log); }

    private static String key(String name) { return name.toLowerCase(Locale.ROOT); }

    private void save() {
        if (dev.basefinder.config.ConfigManager.get() != null)
            dev.basefinder.config.ConfigManager.get().requestSave();
    }

    public void clearAll() { waypoints.clear(); save(); }

    public void importAll(List<String> encodedLines) {
        for (String line : encodedLines) {
            Waypoint w = Waypoint.decode(line);
            if (w != null && !waypoints.containsKey(key(w.name))) waypoints.put(key(w.name), w);
        }
        save();
    }

    public List<String> exportAll() {
        List<String> out = new ArrayList<>();
        for (Waypoint w : waypoints.values()) out.add(w.encode());
        return out;
    }
}
