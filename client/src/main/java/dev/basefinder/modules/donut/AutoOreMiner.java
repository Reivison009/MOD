package dev.basefinder.modules.donut;

import dev.basefinder.core.Category;
import dev.basefinder.core.Module;
import dev.basefinder.core.settings.BooleanSetting;
import dev.basefinder.core.settings.NumberSetting;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.item.ItemStack;
import net.minecraft.item.PickaxeItem;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

/**
 * Auto Ore Miner: mines the nearest ore from your selection inside LOADED
 * chunks (data received from the server only). Coordinates with AutoTool to
 * swap to the best pickaxe when available.
 */
public class AutoOreMiner extends Module {

    public final NumberSetting distance = add(new NumberSetting("Distance", "Max mining distance (blocks)", 5, 3, 8, 1));
    public final NumberSetting delayMs = add(new NumberSetting("Delay", "Extra pause between blocks (ms)", 0, 0, 500, 10));
    public final BooleanSetting coal = add(new BooleanSetting("Coal", "", false));
    public final BooleanSetting iron = add(new BooleanSetting("Iron", "", true));
    public final BooleanSetting copper = add(new BooleanSetting("Copper", "", false));
    public final BooleanSetting gold = add(new BooleanSetting("Gold", "", false));
    public final BooleanSetting redstone = add(new BooleanSetting("Redstone", "", false));
    public final BooleanSetting lapis = add(new BooleanSetting("Lapis", "", false));
    public final BooleanSetting diamond = add(new BooleanSetting("Diamond", "", true));
    public final BooleanSetting emerald = add(new BooleanSetting("Emerald", "", true));
    public final BooleanSetting deepslateOnly = add(new BooleanSetting("Prefer Deepslate", "Mine deepslate variants first", false));
    public final BooleanSetting autoTool = add(new BooleanSetting("Use AutoTool", "Swap to best pickaxe via AutoTool", true));
    public final BooleanSetting requireSwing = add(new BooleanSetting("Server Confirm", "Stop if block is reverted by server (anti-fake)", true));

    private long lastBreak;
    private BlockPos currentTarget;
    private int prevProgress;

    public AutoOreMiner() {
        super("Auto Ore Miner", Category.DONUT,
                "Mines selected ores within reach in loaded chunks. Works with AutoTool for pickaxe swapping.");
    }

    @Override
    protected void onEnable() { ClientTickEvents.END_CLIENT_TICK.register(this::clientTick); }

    @Override
    protected void onDisable() {
        ClientTickEvents.END_CLIENT_TICK.unregister(this::clientTick);
        stopMining();
    }

    private void stopMining() {
        if (mc.interactionManager != null) mc.interactionManager.cancelBlockBreaking();
        currentTarget = null;
        prevProgress = 0;
    }

    private void clientTick(net.minecraft.client.MinecraftClient mc) {
        if (!inGame()) return;
        if (System.currentTimeMillis() - lastBreak < delayMs.get()) return;

        if (currentTarget == null) {
            currentTarget = findNearestOre();
            if (currentTarget == null) return;
            if (autoTool.get()) {
                var at = dev.basefinder.core.ModuleManager.get().get(dev.basefinder.modules.misc.AutoTool.class);
                if (at != null && at.isEnabled()) at.selectFor(currentTarget);
            }
            prevProgress = 0;
        }

        BlockState state = mc.world.getBlockState(currentTarget);
        if (state.isAir() || !isWanted(state.getBlock())) { currentTarget = null; return; }
        if (mc.player.distanceTo(currentTarget.toCenterPos()) > distance.get() + 1.0) { stopMining(); return; }

        ItemStack held = mc.player.getMainHandStack();
        if (!(held.getItem() instanceof PickaxeItem) && autoTool.get()) {
            // still no pickaxe -> give up this target
            currentTarget = null;
            return;
        }

        float hardness = state.calcBlockBreakingDelta(mc.player, mc.world, currentTarget);
        if (hardness <= 0f) { // unbreakable right now (e.g. wrong tool / bedrock)
            currentTarget = null;
            return;
        }

        mc.gameRenderer.updateTargetedEntity(0f);
        mc.interactionManager.attackBlock(currentTarget, net.minecraft.util.math.Direction.UP);
        mc.player.swingHand(net.minecraft.util.Hand.MAIN_HAND);

        int progress = mc.interactionManager.getBlockBreakingProgress();
        if (requireSwing.get() && progress < prevProgress - 2) {
            // server reverted our breaking -> stop to avoid desync spam
            stopMining();
            return;
        }
        prevProgress = progress;

        if (progress >= 9 || hardness >= 1f) {
            lastBreak = System.currentTimeMillis();
            currentTarget = null;
        }
    }

    private BlockPos findNearestOre() {
        BlockPos.Mutable mut = new BlockPos.Mutable();
        BlockPos best = null;
        double bestScore = Double.MAX_VALUE;
        int r = (int) Math.ceil(distance.get());
        var base = mc.player.getBlockPos();
        for (int x = -r; x <= r; x++)
            for (int y = -r; y <= r; y++)
                for (int z = -r; z <= r; z++) {
                    mut.set(base.getX() + x, base.getY() + y, base.getZ() + z);
                    if (!mc.world.isChunkLoaded(mut)) continue;
                    BlockState s = mc.world.getBlockState(mut);
                    if (s.isAir()) continue;
                    if (!isWanted(s.getBlock())) continue;
                    double d = mut.getSquaredDistance(base);
                    if (d > distance.get() * distance.get()) continue;
                    double score = d + (deepslateOnly.get()
                            && Registries.BLOCK.getId(s.getBlock()).getPath().startsWith("deepslate") ? -100 : 0);
                    if (score < bestScore) { bestScore = score; best = mut.toImmutable(); }
                }
        return best;
    }

    private boolean isWanted(Block b) {
        if (!BlockCategory.isOre(b)) return false;
        String id = Registries.BLOCK.getId(b).getPath();
        if (id.startsWith("deepslate_")) id = id.substring("deepslate_".length());
        if (id.startsWith("nether_")) id = id.replace("nether_", "");
        if (id.equals("quartz_ore")) return true; // nether quartz follows nothing else; allow via any toggle? keep simple:
        return switch (id) {
            case "coal_ore" -> coal.get();
            case "iron_ore" -> iron.get();
            case "copper_ore" -> copper.get();
            case "gold_ore" -> gold.get();
            case "redstone_ore" -> redstone.get();
            case "lapis_ore" -> lapis.get();
            case "diamond_ore" -> diamond.get();
            case "emerald_ore" -> emerald.get();
            default -> false;
        };
    }
}
