package dev.basefinder.modules.donut;

import dev.basefinder.core.Category;
import dev.basefinder.core.EventManager;
import dev.basefinder.core.Module;
import dev.basefinder.core.NotificationManager;
import dev.basefinder.core.WaypointManager;
import dev.basefinder.core.settings.BooleanSetting;
import dev.basefinder.core.settings.ColorSetting;
import dev.basefinder.core.settings.NumberSetting;
import dev.basefinder.ui.screen.BaseFinderScreen;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;

/**
 * Base Finder module: continuous chunk scanning of LOADED chunks only,
 * ESP of findings, discoveries panel and Base Analyzer integration.
 */
public class BaseFinderModule extends Module {

    public static BlockScanner scanner; // shared with Auto Ore Miner / panels
    public static BaseAnalyzer analyzer;
    public static List<BaseAnalyzer.Region> regions = new ArrayList<>();
    private static long lastAnalyze = 0L;
    private static boolean filterDirty = true;

    // ---- settings ----
    public final BooleanSetting espBoxes = add(new BooleanSetting("ESP Boxes", "Draw boxes on found blocks", true));
    public final BooleanSetting espFill = add(new BooleanSetting("ESP Fill", "Filled translucent box", false));
    public final BooleanSetting espOutline = add(new BooleanSetting("ESP Outline", "Wireframe outline", true));
    public final BooleanSetting espNames = add(new BooleanSetting("ESP Names", "Show block name above box", true));
    public final BooleanSetting espCoords = add(new BooleanSetting("ESP Coords", "Show XYZ coordinates", false));
    public final BooleanSetting espDist = add(new BooleanSetting("ESP Distance", "Show distance label", true));
    public final BooleanSetting espTracers = add(new BooleanSetting("ESP Tracers", "Lines from crosshair to findings", false));
    public final NumberSetting renderDist = add(new NumberSetting("Render Distance", "Max ESP distance in blocks", 96, 16, 256, 8));
    public final NumberSetting scanRadius = add(new NumberSetting("Scan Radius", "Chunk radius around player (loaded chunks only)", 4, 1, 10, 1));
    public final NumberSetting scanBudget = add(new NumberSetting("Scan Budget", "Chunks snapshotted per tick (lower = lighter)", 2, 1, 8, 1));
    public final BooleanSetting notifyNew = add(new BooleanSetting("Notify", "Notification when new blocks are found", true));
    public final BooleanSetting autoRegionEsp = add(new BooleanSetting("Region ESP", "Highlight analyzer regions in world", true));
    public final BooleanSetting storageCat = add(new BooleanSetting("Storage", "Detect chests/barrels/shulkers", true));
    public final BooleanSetting processingCat = add(new BooleanSetting("Processing", "Detect furnaces/hoppers/crafting", true));
    public final BooleanSetting redstoneCat = add(new BooleanSetting("Redstone", "Detect TNT/observers/rails", true));
    public final BooleanSetting structureCat = add(new BooleanSetting("Structure", "Detect beacons/anvils/gates", true));
    public final BooleanSetting oreCat = add(new BooleanSetting("Ores", "Detect ores (also used by Ore Miner)", false));
    // analyzer
    public final BooleanSetting analyzerOn = add(new BooleanSetting("Base Analyzer", "Group findings into regions", true));
    public final NumberSetting groupRadius = add(new NumberSetting("Group Radius", "Max distance to merge findings into one region", 16, 4, 64, 2));
    public final NumberSetting sensitivity = add(new NumberSetting("Sensitivity", "Higher = classify as base more eagerly", 1.0, 0.25, 3.0, 0.25));
    // colors
    public final ColorSetting colorStorage = add(new ColorSetting("Color Storage", "", 0xFFF0B65C));
    public final ColorSetting colorProcessing = add(new ColorSetting("Color Processing", "", 0xFFB07040));
    public final ColorSetting colorRedstone = add(new ColorSetting("Color Redstone", "", 0xFFEF4444));
    public final ColorSetting colorStructure = add(new ColorSetting("Color Structure", "", 0xFFC084FC));
    public final ColorSetting colorOre = add(new ColorSetting("Color Ores", "", 0xFF4ADE80));

    public BaseFinderModule() {
        super("Base Finder", Category.DONUT,
                "Scans loaded chunks for containers, machines and suspicious blocks. " +
                "Only shows data the server actually sent. Open panel for discoveries & Base Analyzer.");
        setBind(org.lwjgl.glfw.GLFW.GLFW_KEY_B);
    }

    @Override
    protected void onEnable() {
        if (scanner == null) { scanner = new BlockScanner(); analyzer = new BaseAnalyzer(); }
        filterDirty = true;
        ClientTickEvents.END_CLIENT_TICK.register(this::clientTick);
    }

    @Override
    protected void onDisable() {
        ClientTickEvents.END_CLIENT_TICK.unregister(this::clientTick);
    }

    private void clientTick(net.minecraft.client.MinecraftClient mc) {
        if (mc.player == null || mc.world == null) return;
        if (scanner == null) { scanner = new BlockScanner(); analyzer = new BaseAnalyzer(); }

        if (filterDirty) { applyFilter(); filterDirty = false; }
        scanner.setRadius(scanRadius.getInt());
        scanner.setBudget(scanBudget.getInt());

        scanner.tick(mc);

        if (notifyNew.get() && scanner.shouldNotify()) {
            NotificationManager.get().block("Base Finder",
                    scanner.resultCount() + " blocks detected in loaded chunks");
        }

        // Throttled re-analysis: at most every 2s and only when data changed
        if (analyzerOn.get()) {
            long now = System.currentTimeMillis();
            if (now - lastAnalyze > 2000L) {
                lastAnalyze = now;
                Vec3d pos = mc.player.getPos();
                List<BlockScanner.Found> list = scanner.findingsFiltered(pos, f -> categoryEnabled(f.category));
                regions = analyzer.analyze(list, groupRadius.getFloat(), sensitivity.get(), pos);
            }
        } else {
            regions = List.of();
        }
    }

    /** Cache which categories are enabled (read on worker via predicate). */
    public boolean categoryEnabled(BlockCategory c) {
        return switch (c) {
            case STORAGE -> storageCat.get();
            case PROCESSING -> processingCat.get();
            case REDSTONE -> redstoneCat.get();
            case STRUCTURE -> structureCat.get();
            case ORE -> oreCat.get();
        };
    }

    public int colorFor(BlockCategory c) {
        return switch (c) {
            case STORAGE -> colorStorage.get();
            case PROCESSING -> colorProcessing.get();
            case REDSTONE -> colorRedstone.get();
            case STRUCTURE -> colorStructure.get();
            case ORE -> colorOre.get();
        };
    }

    private void applyFilter() {
        if (scanner == null) return;
        scanner.setFilter(state -> {
            BlockCategory c = BlockCategory.of(state);
            if (c == null) return false;
            return switch (c) {
                case STORAGE -> storageCat.get();
                case PROCESSING -> processingCat.get();
                case REDSTONE -> redstoneCat.get();
                case STRUCTURE -> structureCat.get();
                case ORE -> oreCat.get();
            };
        });
    }

    public void markFilterDirty() { filterDirty = true; }

    // ------------------------------------------------------------------ actions

    public void openPanel() {
        mc.setScreen(new BaseFinderScreen(this));
    }

    public void pauseScan() { if (scanner != null) scanner.pause(); }
    public void resumeScan() { if (scanner != null) scanner.resume(); }
    public void clearScan() {
        if (scanner != null) scanner.clearResults();
        regions = List.of();
    }

    public WaypointManager.Waypoint waypointFor(BlockScanner.Found f) {
        String dim = mc.world != null ? mc.world.getRegistryKey().getValue().toString() : "";
        var w = new WaypointManager.Waypoint(f.displayName() + " " + f.pos().getX() + "," + f.pos().getY() + "," + f.pos().getZ(),
                f.pos().getX(), f.pos().getY(), f.pos().getZ(), colorFor(f.category), dim);
        w.source = "basefinder";
        return w;
    }

    public void waypointRegion(BaseAnalyzer.Region r) {
        String dim = mc.world != null ? mc.world.getRegistryKey().getValue().toString() : "";
        var w = new WaypointManager.Waypoint(r.classification.label() + " @" + r.center.getX() + "," + r.center.getZ(),
                r.center.getX(), r.center.getY(), r.center.getZ(), r.classification.color(), dim);
        w.source = "region";
        WaypointManager.get().add(w);
    }

    public static BaseFinderModule get() {
        return dev.basefinder.core.ModuleManager.get().get(BaseFinderModule.class);
    }
}
