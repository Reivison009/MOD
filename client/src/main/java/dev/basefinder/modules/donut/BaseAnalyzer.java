package dev.basefinder.modules.donut;

import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Base Analyzer: groups BlockScanner findings into regions (single-linkage
 * clustering within a configurable radius) and classifies each region using
 * only data actually found. Estimates are labeled as estimates.
 */
public final class BaseAnalyzer {

    public enum Classification {
        ISOLATED("Isolated", 0xFF9CA3AF),
        SMALL("Small Cluster", 0xFF60A5FA),
        STORAGE("Storage Area", 0xFFF0B65C),
        SUSPICIOUS("Suspicious Structure", 0xFFFB923C),
        POSSIBLE_BASE("Possible Base", 0xFFEF4444);

        private final String label; private final int color;
        Classification(String label, int color) { this.label = label; this.color = color; }
        public String label() { return label; }
        public int color() { return color; }
    }

    public static final class Region {
        public final List<BlockScanner.Found> members;
        public final BlockPos center;
        public final int minX, maxX, minY, maxY, minZ, maxZ;
        public Classification classification = Classification.ISOLATED;
        public double distance; // updated vs player

        Region(List<BlockScanner.Found> members) {
            this.members = members;
            long sx = 0, sy = 0, sz = 0;
            int mnx = Integer.MAX_VALUE, mxx = Integer.MIN_VALUE;
            int mny = Integer.MAX_VALUE, mxy = Integer.MIN_VALUE;
            int mnz = Integer.MAX_VALUE, mxz = Integer.MIN_VALUE;
            for (var f : members) {
                BlockPos p = f.pos();
                sx += p.getX(); sy += p.getY(); sz += p.getZ();
                mnx = Math.min(mnx, p.getX()); mxx = Math.max(mxx, p.getX());
                mny = Math.min(mny, p.getY()); mxy = Math.max(mxy, p.getY());
                mnz = Math.min(mnz, p.getZ()); mxz = Math.max(mxz, p.getZ());
            }
            int n = members.size();
            this.center = new BlockPos((int) (sx / n), (int) (sy / n), (int) (sz / n));
            this.minX = mnx; this.maxX = mxx; this.minY = mny;
            this.maxY = mxy; this.minZ = mnz; this.maxZ = mxz;
        }

        public int count(BlockCategory cat) {
            int c = 0;
            for (var f : members) if (f.category() == cat) c++;
            return c;
        }

        public int size() { return members.size(); }

        public String id() {
            return "R " + center.getX() + "," + center.getY() + "," + center.getZ();
        }
    }

    /**
     * Cluster findings with union-find over grid cells of `cell` blocks.
     * Only pairs in neighboring cells are distance-checked, so this stays O(n).
     */
    public List<Region> analyze(List<BlockScanner.Found> findings, double groupRadius,
                                double sensitivity, Vec3d playerPos) {
        if (findings.isEmpty()) return List.of();
        int cell = Math.max(1, (int) Math.floor(groupRadius));
        var cellMap = new java.util.HashMap<Long, List<Integer>>();
        for (int i = 0; i < findings.size(); i++) {
            BlockPos p = findings.get(i).pos();
            long key = cellKey(p.getX() / cell, p.getY() / cell, p.getZ() / cell);
            cellMap.computeIfAbsent(key, k -> new ArrayList<>()).add(i);
        }

        int[] parent = new int[findings.size()];
        for (int i = 0; i < parent.length; i++) parent[i] = i;

        double r2 = groupRadius * groupRadius;
        for (var e : cellMap.entrySet()) {
            long k = e.getKey();
            int cx = (int) (k >> 42), cy = (int) ((k >> 21) & 0x1FFFFF), cz = (int) (k << 42 >> 42);
            for (int dx = -1; dx <= 1; dx++)
                for (int dy = -1; dy <= 1; dy++)
                    for (int dz = -1; dz <= 1; dz++) {
                        List<Integer> other = cellMap.get(cellKey(cx + dx, cy + dy, cz + dz));
                        if (other == null) continue;
                        for (int a : e.getValue())
                            for (int b : other) {
                                if (a >= b) continue;
                                if (findings.get(a).pos().getSquaredDistance(findings.get(b).pos()) <= r2)
                                    union(parent, a, b);
                            }
                    }
        }

        var groups = new java.util.HashMap<Integer, List<BlockScanner.Found>>();
        for (int i = 0; i < findings.size(); i++) {
            groups.computeIfAbsent(find(parent, i), x -> new ArrayList<>()).add(findings.get(i));
        }

        List<Region> out = new ArrayList<>();
        for (var g : groups.values()) {
            Region r = new Region(g);
            r.classification = classify(r, sensitivity);
            r.distance = playerPos.distanceTo(r.center.getX() + 0.5, r.center.getY() + 0.5, r.center.getZ() + 0.5);
            out.add(r);
        }
        out.sort(Comparator.comparingDouble(r -> r.distance));
        return out;
    }

    /** Heuristic classification from real counts only. Never claims certainty. */
    private Classification classify(Region r, double sensitivity) {
        int total = r.size();
        int storage = r.count(BlockCategory.STORAGE);
        int processing = r.count(BlockCategory.PROCESSING);
        int structure = r.count(BlockCategory.STRUCTURE);
        int redstone = r.count(BlockCategory.REDSTONE);

        double need = Math.max(1.0, 6.0 / Math.max(0.25, sensitivity));

        if (total <= 1) return Classification.ISOLATED;
        if (storage >= need * 3 || (storage >= need && processing >= 2 && structure >= 1))
            return Classification.POSSIBLE_BASE;
        if (structure >= 2 && (storage >= need || redstone >= 2))
            return Classification.SUSPICIOUS;
        if (storage >= need) return Classification.STORAGE;
        return Classification.SMALL;
    }

    // ---- union-find helpers ----
    private static int find(int[] p, int a) {
        while (p[a] != a) { p[a] = p[p[a]]; a = p[a]; }
        return a;
    }

    private static void union(int[] p, int a, int b) {
        int ra = find(p, a), rb = find(p, b);
        if (ra != rb) p[rb] = ra;
    }

    private static long cellKey(int x, int y, int z) {
        return ((long) x << 42) | ((long) (y & 0x1FFFFF) << 21) | (z & 0x1FFFFF);
    }
}
