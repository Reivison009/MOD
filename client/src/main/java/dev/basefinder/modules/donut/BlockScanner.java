package dev.basefinder.modules.donut;

import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.HeightLimitView;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.WorldChunk;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Predicate;

/**
 * Scans loaded chunks for interesting blocks WITHOUT touching unloaded ones.
 *
 * Design notes:
 *  - Chunk snapshots (block state arrays) are captured on the client thread
 *    (cheap array reference copy), then parsed on a worker thread. This keeps
 *    the main thread free and avoids world access off-thread.
 *  - Results are deduplicated by position; re-scanned chunks update entries.
 *  - Pause / resume / clear supported. Bounded memory via max results.
 */
public final class BlockScanner {

    public record Found(BlockPos pos, String blockId, String displayName,
                        BlockCategory category, long time) {}

    private final ConcurrentHashMap<Long, Found> results = new ConcurrentHashMap<>();
    private final Set<Long> scannedChunks = Collections.newSetFromMap(new ConcurrentHashMap<>());
    private final AtomicBoolean paused = new AtomicBoolean(false);
    private volatile Predicate<BlockState> filter = s -> true;
    private volatile int radius = 4;
    private volatile int budgetPerTick = 2;      // chunk snapshots per tick
    private volatile int maxResults = 5000;

    private final List<long[]> snapshotQueue = Collections.synchronizedList(new ArrayList<>());
    private final List<Object[]> dataQueue = Collections.synchronizedList(new ArrayList<>());
    private Thread worker;
    private volatile boolean running;
    private long lastNotifyTime;
    private int newSinceNotify;

    public BlockScanner() {
        worker = new Thread(this::workerLoop, "BaseFinder-Scanner");
        worker.setDaemon(true);
        worker.setPriority(Thread.MIN_PRIORITY);
        running = true;
        worker.start();
    }

    // ------------------------------------------------------------------ control

    public void setFilter(Predicate<BlockState> f) { this.filter = f; }
    public void setRadius(int chunks) { this.radius = Math.max(1, Math.min(16, chunks)); }
    public void setBudget(int chunksPerTick) { this.budgetPerTick = Math.max(1, chunksPerTick); }
    public void pause() { paused.set(true); }
    public void resume() { paused.set(false); }
    public boolean isPaused() { return paused.get(); }

    public void resetScanState() {
        scannedChunks.clear();
        synchronized (snapshotQueue) { snapshotQueue.clear(); }
    }

    public void clearResults() {
        results.clear();
        resetScanState();
    }

    /** Snapshot of current findings sorted by distance from player. */
    public List<Found> findingsSorted(net.minecraft.util.math.Vec3d from) {
        List<Found> list = new ArrayList<>(results.values());
        list.sort(Comparator.comparingDouble(f ->
                from.distanceTo(f.pos().getX() + 0.5, f.pos().getY() + 0.5, f.pos().getZ() + 0.5)));
        return list;
    }

    public List<Found> findingsFiltered(net.minecraft.util.math.Vec3d from, Predicate<Found> p) {
        List<Found> list = new ArrayList<>();
        for (Found f : results.values()) if (p.test(f)) list.add(f);
        list.sort(Comparator.comparingDouble(f ->
                from.distanceTo(f.pos().getX() + 0.5, f.pos().getY() + 0.5, f.pos().getZ() + 0.5)));
        return list;
    }

    public int resultCount() { return results.size(); }
    public int scannedCount() { return scannedChunks.size(); }
    public boolean remove(BlockPos pos) { return results.remove(pos.asLong()) != null; }

    public long lastNotifyWindowMs() { return 8000L; }
    public boolean shouldNotify() {
        long now = System.currentTimeMillis();
        if (now - lastNotifyTime > 8000L && newSinceNotify > 0) {
            lastNotifyTime = now;
            newSinceNotify = 0;
            return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ ticking

    /** Called on the client thread once per tick while active. */
    public void tick(MinecraftClient mc) {
        if (paused.get() || mc.player == null || mc.world == null) return;

        ChunkPos center = mc.player.getChunkPos();
        int budget = Math.max(1, budgetPerTick);

        // Queue nearby unscanned chunks, closest first.
        int r = radius;
        outer:
        for (int d = 0; d <= r; d++) {
            for (int dx = -d; dx <= d; dx++) {
                for (int dz = -d; dz <= d; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != d) continue;
                    long key = ChunkPos.toLong(center.x + dx, center.z + dz);
                    if (scannedChunks.contains(key)) continue;
                    WorldChunk chunk = mc.world.getChunkManager()
                            .getWorld(center.x + dx, center.z + dz, false, false);
                    if (chunk == null || !chunk.isLoaded()) continue;
                    snapshotChunk(chunk);
                    scannedChunks.add(key);
                    if (--budget <= 0) break outer;
                }
            }
        }
    }

    /** Capture raw palette arrays on the client thread. */
    private void snapshotChunk(WorldChunk chunk) {
        ChunkSection[] sections = chunk.getSectionArray();
        int bottomY = chunk.getBottomY();
        List<Object[]> packed = new ArrayList<>();
        for (int i = 0; i < sections.length; i++) {
            ChunkSection sec = sections[i];
            if (sec == null || sec.isEmpty()) continue;
            var states = sec.getBlockStateContainer();
            // paletted container -> cheap full-array read happens in worker? Not thread-safe.
            // So we extract the states on the client thread into an Object[] of BlockStates.
            int size = states.getSize();
            BlockState[] arr = new BlockState[size];
            for (int j = 0; j < size; j++) arr[j] = states.get(j);
            packed.add(new Object[]{chunk.getPos().toLong(), bottomY + i * 16, arr});
        }
        if (!packed.isEmpty()) {
            synchronized (dataQueue) {
                // bound queue depth to protect memory during heavy chunk loads
                while (dataQueue.size() > 96) dataQueue.remove(0);
                dataQueue.addAll(packed);
            }
        }
    }

    // ------------------------------------------------------------------ worker

    private void workerLoop() {
        BlockPos.Mutable mut = new BlockPos.Mutable();
        while (running) {
            Object[] item = null;
            synchronized (dataQueue) {
                if (!dataQueue.isEmpty()) item = dataQueue.remove(0);
            }
            if (item == null) {
                try { Thread.sleep(15); } catch (InterruptedException e) { return; }
                continue;
            }
            if (paused.get()) {
                // put it back at head so nothing is lost when resuming
                synchronized (dataQueue) { dataQueue.add(0, item); }
                try { Thread.sleep(50); } catch (InterruptedException e) { return; }
                continue;
            }
            try {
                long chunkKey = (long) item[0];
                int baseY = (int) item[1];
                BlockState[] arr = (BlockState[]) item[2];
                int cx = ChunkPos.getX(chunkKey), cz = ChunkPos.getZ(chunkKey);
                Predicate<BlockState> f = filter;

                int index = 0;
                for (int y = 0; y < 16; y++) {
                    for (int z = 0; z < 16; z++) {
                        for (int x = 0; x < 16; x++) {
                            BlockState s = arr[index++];
                            if (s.isAir()) continue;
                            BlockCategory cat = BlockCategory.of(s);
                            if (cat == null) continue;
                            if (!f.test(s)) continue;
                            mut.set(cx * 16 + x, baseY + y, cz * 16 + z);
                            long posKey = mut.asLong();
                            if (!results.containsKey(posKey)) newSinceNotify++;
                            if (results.size() >= maxResults) trimFarthest();
                            var id = net.minecraft.registry.Registries.BLOCK.getId(s.getBlock());
                            results.put(posKey, new Found(mut.toImmutable(),
                                    id.toString(), pretty(id.getPath()), cat, System.currentTimeMillis()));
                        }
                    }
                }
            } catch (Throwable ignored) {}
        }
    }

    private void trimFarthest() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) { results.clear(); return; }
        var from = mc.player.getPos();
        Long worst = null; double worstD = -1;
        for (var e : results.entrySet()) {
            double d = from.squaredDistanceTo(e.getValue().pos().getX(),
                    e.getValue().pos().getY(), e.getValue().pos().getZ());
            if (d > worstD) { worstD = d; worst = e.getKey(); }
        }
        if (worst != null) results.remove(worst);
    }

    private static String pretty(String path) {
        StringBuilder sb = new StringBuilder();
        for (char c : path.toCharArray()) {
            if (c == '_') sb.append(' ');
            else if (sb.length() > 0 && sb.charAt(sb.length() - 1) == ' ') sb.append(Character.toUpperCase(c));
            else sb.append(c);
        }
        if (sb.length() > 0) sb.setCharAt(0, Character.toUpperCase(sb.charAt(0)));
        return sb.toString();
    }

    public void shutdown() {
        running = false;
        if (worker != null) worker.interrupt();
    }
}
