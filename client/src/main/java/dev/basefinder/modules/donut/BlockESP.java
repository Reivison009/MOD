package dev.basefinder.modules.donut;

import dev.basefinder.core.Category;
import dev.basefinder.core.Module;
import dev.basefinder.core.settings.BooleanSetting;
import dev.basefinder.core.settings.ColorSetting;
import dev.basefinder.core.settings.NumberSetting;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.block.Block;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

/**
 * Block ESP: highlights user-selected blocks in LOADED chunks only.
 * Reuses the shared scanning pipeline of Base Finder with a custom filter.
 */
public class BlockESP extends Module {

    public final NumberSetting distance = add(new NumberSetting("Distance", "Max render/scan distance (blocks)", 64, 16, 128, 8));
    public final BooleanSetting showFill = add(new BooleanSetting("Fill", "Filled translucent box", true));
    public final BooleanSetting showOutline = add(new BooleanSetting("Outline", "Wireframe outline", true));
    public final BooleanSetting showNames = add(new BooleanSetting("Names", "Show block name", true));
    public final BooleanSetting showCoords = add(new BooleanSetting("Coords", "Show XYZ coordinates", true));
    public final BooleanSetting showDist = add(new BooleanSetting("Distance Label", "Show distance", false));
    public final BooleanSetting showTracers = add(new BooleanSetting("Tracers", "Lines to highlighted blocks", false));
    public final NumberSetting fillAlpha = add(new NumberSetting("Fill Alpha", "Transparency of fill 0-255", 70, 0, 255, 5));
    public final ColorSetting color = add(new ColorSetting("Color", "Highlight color", 0xFF3E8BFF));
    public final BooleanSetting catStorage = add(new BooleanSetting("Cat: Storage", "Include all storage blocks in selection", false));
    public final BooleanSetting catOres = add(new BooleanSetting("Cat: Ores", "Include all ores in selection", false));
    public final BooleanSetting catRedstone = add(new BooleanSetting("Cat: Redstone", "Include redstone-related blocks", false));
    public final dev.basefinder.core.settings.StringSetting blockList = add(
            new dev.basefinder.core.settings.StringSetting("Blocks",
                    "Comma separated block ids, e.g. minecraft:diamond_ore,minecraft:obsidian", "minecraft:diamond_ore"));

    private java.util.Set<Block> selected = java.util.Set.of();
    private boolean dirty = true;

    public BlockESP() {
        super("Block ESP", Category.DONUT,
                "Highlights chosen blocks inside loaded chunks. Add blocks by id or enable category presets.");
    }

    @Override
    protected void onEnable() {
        ClientTickEvents.END_CLIENT_TICK.register(this::clientTick);
        dirty = true;
    }

    @Override
    protected void onDisable() {
        ClientTickEvents.END_CLIENT_TICK.unregister(this::clientTick);
    }

    private void clientTick(net.minecraft.client.MinecraftClient mc) {
        if (BaseFinderModule.scanner == null) return; // scanner ticks via Base Finder
        if (dirty) { rebuildFilter(); dirty = false; }
    }

    /** Called by settings change hook. */
    public void markDirty() { dirty = true; }

    private void rebuildFilter() {
        java.util.Set<Block> set = new java.util.HashSet<>();
        for (String token : blockList.get().split(",")) {
            String t = token.trim();
            if (t.isEmpty()) continue;
            try {
                Block b = Registries.BLOCK.get(Identifier.tryParse(t));
                if (b != null && b != net.minecraft.block.Blocks.AIR) set.add(b);
            } catch (Exception ignored) {}
        }
        if (catStorage.get()) {
            for (var s : Registries.BLOCK) {
                var st = s.getDefaultState();
                if (BlockCategory.of(st) == BlockCategory.STORAGE) set.add(s);
            }
        }
        if (catOres.get()) {
            for (var s : Registries.BLOCK) if (BlockCategory.isOre(s)) set.add(s);
        }
        if (catRedstone.get()) {
            for (var s : Registries.BLOCK) {
                var st = s.getDefaultState();
                if (BlockCategory.of(st) == BlockCategory.REDSTONE) set.add(s);
            }
        }
        selected = set;
        // The ESP draws from the shared scanner but filters at draw time using `selected`.
    }

    public boolean isSelected(Block b) { return selected.contains(b); }
    public java.util.Set<Block> selected() { return selected; }
}
