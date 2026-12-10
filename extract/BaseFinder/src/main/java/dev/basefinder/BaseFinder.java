package dev.basefinder;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.block.AbstractFurnaceBlock;
import net.minecraft.block.BarrelBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.DispenserBlock;
import net.minecraft.block.EnderChestBlock;
import net.minecraft.block.HopperBlock;
import net.minecraft.block.ShulkerBoxBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.network.packet.s2c.play.PlaySoundFromEntityS2CPacket;
import net.minecraft.network.packet.s2c.play.PlaySoundS2CPacket;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.chunk.WorldChunk;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Base Finder – locates player-made structures by scanning loaded chunks
 * for storage blocks / amethyst and by listening to relevant sounds.
 */
public final class BaseFinder {
    private static final int CHUNK_RADIUS = 4;          // ~64 blocks
    private static final int MAX_MARKERS = 350;
    private static final long SOUND_TTL_MS = 25_000L;
    private static final double MAX_RENDER_DIST = 128.0;

    private static boolean enabled = false;
    private static final List<Marker> markers = new ArrayList<>();
    private static final List<SoundAlert> soundAlerts = new ArrayList<>();
    private static final Set<Long> scanned = new HashSet<>();
    private static final List<ChunkPos> queue = new ArrayList<>();
    private static int queueIndex = 0;
    private static ChunkPos lastCenter = null;

    private BaseFinder() {}

    // ------------------------------------------------------------------ toggle

    public static void toggle() {
        enabled = !enabled;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player != null) {
            client.player.sendMessage(
                    Text.literal("§b[BaseFinder] §f" + (enabled ? "§aON" : "§cOFF")),
                    true
            );
        }
        if (!enabled) {
            clear();
        } else {
            rebuildQueue(client);
        }
    }

    public static boolean isEnabled() {
        return enabled;
    }

    private static void clear() {
        markers.clear();
        soundAlerts.clear();
        scanned.clear();
        queue.clear();
        queueIndex = 0;
        lastCenter = null;
    }

    // ------------------------------------------------------------------ tick

    public static void tick(MinecraftClient client) {
        pruneSounds();
        if (!enabled || client.player == null || client.world == null) {
            return;
        }

        ChunkPos center = client.player.getChunkPos();
        if (lastCenter == null || lastCenter.x != center.x || lastCenter.z != center.z || queue.isEmpty()) {
            rebuildQueue(client);
        }

        // Scan a few chunks per tick
        int budget = 3;
        while (budget-- > 0 && queueIndex < queue.size()) {
            ChunkPos cp = queue.get(queueIndex++);
            long key = ChunkPos.toLong(cp.x, cp.z);
            if (scanned.contains(key)) continue;

            WorldChunk chunk = client.world.getChunk(cp.x, cp.z);
            if (chunk != null) {
                scanChunk(chunk);
                scanned.add(key);
            }
        }

        // Keep marker list bounded
        if (markers.size() > MAX_MARKERS && client.player != null) {
            Vec3d playerPos = client.player.getPos();
            markers.sort(Comparator.comparingDouble(m ->
                    playerPos.squaredDistanceTo(m.pos.getX() + 0.5, m.pos.getY() + 0.5, m.pos.getZ() + 0.5)));
            while (markers.size() > MAX_MARKERS) {
                markers.remove(markers.size() - 1);
            }
        }
    }

    private static void rebuildQueue(MinecraftClient client) {
        queue.clear();
        scanned.clear();
        markers.clear();
        queueIndex = 0;
        if (client.player == null) return;

        ChunkPos center = client.player.getChunkPos();
        lastCenter = center;

        for (int dx = -CHUNK_RADIUS; dx <= CHUNK_RADIUS; dx++) {
            for (int dz = -CHUNK_RADIUS; dz <= CHUNK_RADIUS; dz++) {
                queue.add(new ChunkPos(center.x + dx, center.z + dz));
            }
        }
        // Prefer closer chunks first
        queue.sort(Comparator.comparingInt(cp -> {
            int ax = Math.abs(cp.x - center.x);
            int az = Math.abs(cp.z - center.z);
            return ax * ax + az * az;
        }));
    }

    // ------------------------------------------------------------------ scanning

    private static void scanChunk(WorldChunk chunk) {
        int minY = chunk.getBottomY();
        int maxY = chunk.getTopYInclusive();
        BlockPos.Mutable mut = new BlockPos.Mutable();
        int startX = chunk.getPos().getStartX();
        int startZ = chunk.getPos().getStartZ();

        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                for (int y = minY; y <= maxY; y++) {
                    mut.set(startX + x, y, startZ + z);
                    BlockState state = chunk.getBlockState(mut);
                    Kind kind = classify(state);
                    if (kind != null) {
                        markers.add(new Marker(mut.toImmutable(), kind));
                    }
                }
            }
        }
    }

    private static Kind classify(BlockState state) {
        Block block = state.getBlock();
        if (block == Blocks.AMETHYST_CLUSTER
                || block == Blocks.LARGE_AMETHYST_BUD
                || block == Blocks.MEDIUM_AMETHYST_BUD
                || block == Blocks.SMALL_AMETHYST_BUD) {
            return Kind.AMETHYST;
        }
        if (block == Blocks.BUDDING_AMETHYST) return Kind.BUDDING;
        if (block instanceof ChestBlock) return Kind.CHEST;
        if (block instanceof EnderChestBlock) return Kind.ENDER_CHEST;
        if (block instanceof BarrelBlock) return Kind.BARREL;
        if (block instanceof ShulkerBoxBlock) return Kind.SHULKER;
        if (block instanceof HopperBlock) return Kind.HOPPER;
        if (block instanceof AbstractFurnaceBlock) return Kind.FURNACE;
        if (block instanceof DispenserBlock) return Kind.DISPENSER;
        return null;
    }

    // ------------------------------------------------------------------ sounds (called from mixin)

    public static void onPlaySound(PlaySoundS2CPacket packet) {
        if (!enabled) return;
        SoundEvent sound = packet.getSound().value();
        handleSound(sound, packet.getX(), packet.getY(), packet.getZ());
    }

    public static void onPlaySoundFromEntity(PlaySoundFromEntityS2CPacket packet) {
        if (!enabled) return;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world == null) return;
        var entity = client.world.getEntityById(packet.getEntityId());
        if (entity == null) return;
        Vec3d pos = entity.getPos();
        handleSound(packet.getSound().value(), pos.x, pos.y, pos.z);
    }

    private static void handleSound(SoundEvent sound, double x, double y, double z) {
        String label = null;
        if (sound == SoundEvents.BLOCK_CHEST_OPEN || sound == SoundEvents.BLOCK_CHEST_CLOSE
                || sound == SoundEvents.BLOCK_ENDER_CHEST_OPEN || sound == SoundEvents.BLOCK_ENDER_CHEST_CLOSE
                || sound == SoundEvents.BLOCK_BARREL_OPEN || sound == SoundEvents.BLOCK_BARREL_CLOSE
                || sound == SoundEvents.BLOCK_SHULKER_BOX_OPEN || sound == SoundEvents.BLOCK_SHULKER_BOX_CLOSE) {
            label = "Storage";
        } else if (sound == SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME
                || sound == SoundEvents.BLOCK_AMETHYST_BLOCK_HIT
                || sound == SoundEvents.BLOCK_AMETHYST_BLOCK_PLACE
                || sound == SoundEvents.BLOCK_AMETHYST_BLOCK_STEP
                || sound == SoundEvents.BLOCK_AMETHYST_BLOCK_FALL
                || sound == SoundEvents.BLOCK_AMETHYST_BLOCK_BREAK) {
            label = "Amethyst";
        } else if (sound == SoundEvents.BLOCK_FURNACE_FIRE_CRACKLE
                || sound == SoundEvents.BLOCK_BLASTFURNACE_FIRE_CRACKLE
                || sound == SoundEvents.BLOCK_SMOKER_SMOKE) {
            label = "Furnace";
        }
        if (label == null) return;

        // Merge nearby identical alerts
        for (SoundAlert a : soundAlerts) {
            if (a.label.equals(label)
                    && Math.abs(a.x - x) < 5 && Math.abs(a.y - y) < 5 && Math.abs(a.z - z) < 5) {
                a.count++;
                a.time = System.currentTimeMillis();
                return;
            }
        }
        soundAlerts.add(new SoundAlert(label, x, y, z));
        if (soundAlerts.size() > 15) {
            soundAlerts.remove(0);
        }
    }

    private static void pruneSounds() {
        long now = System.currentTimeMillis();
        soundAlerts.removeIf(a -> now - a.time > SOUND_TTL_MS);
    }

    // ------------------------------------------------------------------ world render (ESP)

    public static void onWorldRender(WorldRenderContext context) {
        if (!enabled || markers.isEmpty()) return;

        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return;

        Camera camera = context.camera();
        Vec3d cam = camera.getPos();
        VertexConsumerProvider consumers = context.consumers();
        if (consumers == null) return;

        Matrix4f matrix = context.matrixStack().peek().getPositionMatrix();
        VertexConsumer lines = consumers.getBuffer(RenderLayer.getLines());
        if (lines == null) return;

        double maxDistSq = MAX_RENDER_DIST * MAX_RENDER_DIST;
        int drawn = 0;

        for (Marker m : markers) {
            if (drawn >= MAX_MARKERS) break;

            double dx = m.pos.getX() + 0.5 - cam.x;
            double dy = m.pos.getY() + 0.5 - cam.y;
            double dz = m.pos.getZ() + 0.5 - cam.z;
            if (dx * dx + dy * dy + dz * dz > maxDistSq) continue;

            float r = ((m.kind.color >> 16) & 0xFF) / 255f;
            float g = ((m.kind.color >> 8) & 0xFF) / 255f;
            float b = (m.kind.color & 0xFF) / 255f;
            float a = 0.9f;

            double x0 = m.pos.getX() - cam.x;
            double y0 = m.pos.getY() - cam.y;
            double z0 = m.pos.getZ() - cam.z;
            double x1 = x0 + 1.0;
            double y1 = y0 + 1.0;
            double z1 = z0 + 1.0;

            // 12 edges of the box
            line(lines, matrix, x0, y0, z0, x1, y0, z0, r, g, b, a);
            line(lines, matrix, x0, y0, z0, x0, y1, z0, r, g, b, a);
            line(lines, matrix, x0, y0, z0, x0, y0, z1, r, g, b, a);
            line(lines, matrix, x1, y1, z1, x0, y1, z1, r, g, b, a);
            line(lines, matrix, x1, y1, z1, x1, y0, z1, r, g, b, a);
            line(lines, matrix, x1, y1, z1, x1, y1, z0, r, g, b, a);
            line(lines, matrix, x1, y0, z0, x1, y1, z0, r, g, b, a);
            line(lines, matrix, x1, y0, z0, x1, y0, z1, r, g, b, a);
            line(lines, matrix, x0, y1, z0, x1, y1, z0, r, g, b, a);
            line(lines, matrix, x0, y1, z0, x0, y1, z1, r, g, b, a);
            line(lines, matrix, x0, y0, z1, x1, y0, z1, r, g, b, a);
            line(lines, matrix, x0, y0, z1, x0, y1, z1, r, g, b, a);

            drawn++;
        }
    }

    private static void line(VertexConsumer v, Matrix4f mat,
                             double x1, double y1, double z1,
                             double x2, double y2, double z2,
                             float r, float g, float b, float a) {
        v.vertex(mat, (float) x1, (float) y1, (float) z1).color(r, g, b, a).normal(0f, 1f, 0f);
        v.vertex(mat, (float) x2, (float) y2, (float) z2).color(r, g, b, a).normal(0f, 1f, 0f);
    }

    // ------------------------------------------------------------------ HUD

    public static void onHudRender(DrawContext ctx) {
        if (!enabled) return;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.textRenderer == null) return;

        Map<Kind, Integer> counts = new EnumMap<>(Kind.class);
        for (Marker m : markers) {
            counts.merge(m.kind, 1, Integer::sum);
        }

        List<String> lines = new ArrayList<>();
        List<Integer> colors = new ArrayList<>();

        lines.add("Base Finder  [B]");
        colors.add(0xFFE5EFF9);

        if (markers.isEmpty()) {
            lines.add("Scanning... " + scanned.size() + " chunks");
            colors.add(0xFFB3C3D3);
        } else {
            lines.add(markers.size() + " blocks found");
            colors.add(0xFFB3C3D3);
        }

        List<Kind> sorted = new ArrayList<>(counts.keySet());
        sorted.sort(Comparator.comparingInt((Kind k) -> -counts.getOrDefault(k, 0)));
        for (int i = 0; i < Math.min(6, sorted.size()); i++) {
            Kind k = sorted.get(i);
            lines.add(k.label + ": " + counts.get(k) + nearestInfo(client, k));
            colors.add(0xFF000000 | k.color);
        }

        for (int i = 0; i < Math.min(4, soundAlerts.size()); i++) {
            SoundAlert a = soundAlerts.get(i);
            double dist = Math.sqrt(client.player.squaredDistanceTo(a.x, a.y, a.z));
            lines.add(a.label + (a.count > 1 ? " x" + a.count : "") + "  " + Math.round(dist) + "m");
            colors.add(0xFFFFB07A);
        }

        int width = 0;
        for (String s : lines) {
            width = Math.max(width, client.textRenderer.getWidth(s));
        }
        width += 16;
        int height = lines.size() * 11 + 10;
        int x = ctx.getScaledWindowWidth() - width - 8;
        int y = ctx.getScaledWindowHeight() - height - 8;

        ctx.fill(x, y, x + width, y + height, 0xC0141C27);
        ctx.fill(x, y, x + width, y + 1, 0xFF3A4150);

        for (int i = 0; i < lines.size(); i++) {
            ctx.drawTextWithShadow(client.textRenderer, Text.literal(lines.get(i)),
                    x + 8, y + 6 + i * 11, colors.get(i));
        }
    }

    private static String nearestInfo(MinecraftClient client, Kind kind) {
        Marker best = null;
        double bestDist = Double.MAX_VALUE;
        for (Marker m : markers) {
            if (m.kind != kind) continue;
            double d = client.player.squaredDistanceTo(
                    m.pos.getX() + 0.5, m.pos.getY() + 0.5, m.pos.getZ() + 0.5);
            if (d < bestDist) {
                bestDist = d;
                best = m;
            }
        }
        if (best == null) return "";
        return "  " + best.pos.getX() + "," + best.pos.getY() + "," + best.pos.getZ()
                + " (" + Math.round(Math.sqrt(bestDist)) + "m)";
    }

    // ------------------------------------------------------------------ data

    private enum Kind {
        AMETHYST("Amethyst", 0xC46BFF),
        BUDDING("Budding", 0x7B4BD6),
        CHEST("Chest", 0xF0B65C),
        ENDER_CHEST("Ender Chest", 0x6B3FA0),
        BARREL("Barrel", 0xC48A4A),
        SHULKER("Shulker", 0xD47AC8),
        HOPPER("Hopper", 0x8A8A8A),
        FURNACE("Furnace", 0xB07040),
        DISPENSER("Dispenser", 0x707070);

        final String label;
        final int color;

        Kind(String label, int color) {
            this.label = label;
            this.color = color;
        }
    }

    private record Marker(BlockPos pos, Kind kind) {}

    private static final class SoundAlert {
        final String label;
        final double x, y, z;
        long time;
        int count = 1;

        SoundAlert(String label, double x, double y, double z) {
            this.label = label;
            this.x = x;
            this.y = y;
            this.z = z;
            this.time = System.currentTimeMillis();
        }
    }
}
