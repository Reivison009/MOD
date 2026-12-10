package dev.basefinder.core;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Box;

import java.util.List;

/**
 * Tracks the current target for combat-related modules and the Target HUD.
 * Selection respects friends/enemies settings and module range.
 */
public final class TargetManager {
    private static TargetManager instance;
    public static TargetManager get() { return instance; }

    private LivingEntity target;
    private long lastUpdate;

    private TargetManager() {}

    public static void init() { instance = new TargetManager(); }

    public LivingEntity getTarget() {
        if (target != null && (target.isRemoved() || !target.isAlive()
                || System.currentTimeMillis() - lastUpdate > 2000L)) {
            target = null;
        }
        return target;
    }

    public void setTarget(Entity e) {
        if (e instanceof LivingEntity le) {
            this.target = le;
            this.lastUpdate = System.currentTimeMillis();
        } else {
            this.target = null;
        }
    }

    public void clear() { this.target = null; }

    /** Best player target within range (used by KillAura/AimAssist/TargetHUD). */
    public AbstractClientPlayerEntity findBest(double range, boolean ignoreWalls, boolean includeFriends) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.world == null) return null;
        AbstractClientPlayerEntity best = null;
        double bestD = Double.MAX_VALUE;
        List<AbstractClientPlayerEntity> players =
                FriendManager.visiblePlayers(!includeFriends, true);
        for (AbstractClientPlayerEntity p : players) {
            double d = mc.player.distanceTo(p);
            if (d > range) continue;
            if (!ignoreWalls) {
                Box b = p.getBoundingBox();
                var hit = mc.world.raycast(new net.minecraft.world.RaycastContext(
                        mc.player.getEyePos(),
                        new net.minecraft.util.math.Vec3d(b.getCenterX(), b.getCenterY(), b.getCenterZ()),
                        net.minecraft.world.RaycastContext.ShapeType.COLLIDER,
                        net.minecraft.world.RaycastContext.FluidHandling.NONE, mc.player));
                if (hit != null && hit.getType() == net.minecraft.util.hit.HitResult.Type.BLOCK
                        && hit.getPos().squaredDistanceTo(mc.player.getEyePos()) < d * d) {
                    continue;
                }
            }
            // enemies first via slight distance bias
            double score = EnemyManager.get().isEnemy(p.getName().getString()) ? d - 100.0 : d;
            if (score < bestD) { bestD = score; best = p; }
        }
        return best;
    }
}
