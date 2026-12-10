package dev.basefinder.modules.donut;

import net.minecraft.block.AbstractFurnaceBlock;
import net.minecraft.block.BarrelBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.DispenserBlock;
import net.minecraft.block.EnderChestBlock;
import net.minecraft.block.FenceGateBlock;
import net.minecraft.block.HopperBlock;
import net.minecraft.block.ShulkerBoxBlock;
import net.minecraft.block.TntBlock;
import net.minecraft.block.entity.BeaconBlockEntity;
import net.minecraft.registry.tag.BlockTags;

/** Block categories used by Base Finder, Block ESP and Auto Ore Miner. */
public enum BlockCategory {
    STORAGE("Storage"),
    PROCESSING("Processing"),
    ORE("Ores"),
    REDSTONE("Redstone"),
    STRUCTURE("Structure");

    private final String label;
    BlockCategory(String label) { this.label = label; }
    public String label() { return label; }

    /** Returns category for a block state or null if not tracked. */
    public static BlockCategory of(BlockState state) {
        Block b = state.getBlock();
        if (b instanceof ChestBlock || b instanceof EnderChestBlock || b instanceof BarrelBlock
                || b instanceof ShulkerBoxBlock) return STORAGE;
        if (b == Blocks.TRAPPED_CHEST) return STORAGE;
        if (b instanceof AbstractFurnaceBlock || b instanceof HopperBlock
                || b == Blocks.CRAFTING_TABLE || b == Blocks.BREWING_STAND
                || b == Blocks.CAULDRON || b == Blocks.GRINDSTONE
                || b == Blocks.SMITHING_TABLE || b == Blocks.STONECUTTER) return PROCESSING;
        if (isOre(b)) return ORE;
        if (b instanceof TntBlock || b == Blocks.OBSERVER || b == Blocks.LEVER
                || b == Blocks.REDSTONE_BLOCK || b == Blocks.REDSTONE_TORCH
                || b == Blocks.REPEATER || b == Blocks.COMPARATOR
                || b == Blocks.DISPENSER || b == Blocks.DROPPER
                || b == Blocks.RAIL || b == Blocks.ACTIVATOR_RAIL
                || b == Blocks.DETECTOR_RAIL || b == Blocks.POWERED_RAIL) return REDSTONE;
        if (b instanceof FenceGateBlock || b == Blocks.BEACON || b == Blocks.ENCHANTING_TABLE
                || b == Blocks.ANVIL || b == Blocks.CHIPPED_ANVIL || b == Blocks.DAMAGED_ANVIL
                || b == Blocks.LODESTONE || b == Blocks.RESPAWN_ANCHOR
                || b == Blocks.SPAWNER || b == Blocks.END_PORTAL_FRAME
                || b == Blocks.CRYING_OBSIDIAN || b == Blocks.OBSIDIAN
                || b == Blocks.BUDDING_AMETHYST || b == Blocks.AMETHYST_CLUSTER
                || b == Blocks.LAVA_CAULDRON || b == Blocks.JIGSAW
                || b == Blocks.COMMAND_BLOCK || b == Blocks.SCAFFOLDING
                || b == Blocks.POINTED_DRIPSTONE || b == Blocks.COPPER_BULB) return STRUCTURE;
        return null;
    }

    public static boolean isOre(Block b) {
        var s = b.getDefaultState();
        return s.isIn(BlockTags.COAL_ORES) || s.isIn(BlockTags.IRON_ORES)
                || s.isIn(BlockTags.COPPER_ORES) || s.isIn(BlockTags.GOLD_ORES)
                || s.isIn(BlockTags.REDSTONE_ORES) || s.isIn(BlockTags.EMERALD_ORES)
                || s.isIn(BlockTags.LAPIS_ORES) || s.isIn(BlockTags.DIAMOND_ORES)
                || DEEPSLATE_EXTRA.contains(b);
    }

    private static final java.util.Set<Block> DEEPSLATE_EXTRA = java.util.Set.of(
            Blocks.DEEPSLATE_COAL_ORE, Blocks.DEEPSLATE_IRON_ORE, Blocks.DEEPSLATE_COPPER_ORE,
            Blocks.DEEPSLATE_GOLD_ORE, Blocks.DEEPSLATE_REDSTONE_ORE, Blocks.DEEPSLATE_EMERALD_ORE,
            Blocks.DEEPSLATE_LAPIS_ORE, Blocks.DEEPSLATE_DIAMOND_ORE,
            Blocks.NETHER_QUARTZ_ORE, Blocks.NETHER_GOLD_ORE, Blocks.ANCIENT_DEBRIS);

    /** Default highlight color per category. */
    public int defaultColor() {
        return switch (this) {
            case STORAGE -> 0xFFF0B65C;
            case PROCESSING -> 0xFFB07040;
            case ORE -> 0xFF4ADE80;
            case REDSTONE -> 0xFFEF4444;
            case STRUCTURE -> 0xFFC084FC;
        };
    }
}
