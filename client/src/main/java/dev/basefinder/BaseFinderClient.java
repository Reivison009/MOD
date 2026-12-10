package dev.basefinder;

import dev.basefinder.config.ConfigManager;
import dev.basefinder.core.Category;
import dev.basefinder.core.EventManager;
import dev.basefinder.core.KeybindManager;
import dev.basefinder.core.ModuleManager;
import dev.basefinder.modules.blatant.*;
import dev.basefinder.modules.combat.*;
import dev.basefinder.modules.donut.*;
import dev.basefinder.modules.misc.*;
import dev.basefinder.modules.visuals.*;
import dev.basefinder.render.RenderManager;
import dev.basefinder.ui.hud.HUDManager;
import net.fabricmc.api.ClientModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * BaseFinder 2.0 - client entrypoint for Minecraft 1.21.5 / Fabric.
 */
public class BaseFinderClient implements ClientModInitializer {
    public static final String MOD_ID = "basefinder";
    public static final String MOD_NAME = "BaseFinder";
    public static final String VERSION = "2.0.0";
    public static final Logger LOGGER = LoggerFactory.getLogger("BaseFinder");

    /** Accent color (blue identity). */
    public static final int ACCENT = 0x3E8BFF;
    public static final int ACCENT_SOFT = 0x7FB4FF;

    private static BaseFinderClient instance;

    public static BaseFinderClient get() { return instance; }

    @Override
    public void onInitializeClient() {
        instance = this;
        LOGGER.info("BaseFinder {} initializing (MC 1.21.5)", VERSION);

        // 1. Categories (fixed order)
        Category.init();

        // 2. Event bus + managers
        EventManager.init();
        ModuleManager.init();
        registerModules();

        // 3. Config / profiles / friends / enemies / waypoints (loads persisted data)
        ConfigManager.init();

        // 4. Render & HUD systems
        RenderManager.init();
        HUDManager.init();

        // 5. Keybinds (uses persisted binds)
        KeybindManager.init();

        LOGGER.info("BaseFinder {} ready: {} modules", VERSION, ModuleManager.get().getModules().size());
    }

    private void registerModules() {
        ModuleManager m = ModuleManager.get();

        // ---- Combat ----
        m.register(new AimAssist());
        m.register(new AutoClicker());
        m.register(new AutoCrystal());
        m.register(new AutoHitCrystal());
        m.register(new CrystalOptimizer());
        m.register(new AutoHotbar());
        m.register(new AutoInventoryTotem());
        m.register(new AutoJumpReset());
        m.register(new AutoShieldBreaker());
        m.register(new AutoTotem());
        m.register(new AutoXP());
        m.register(new BowAimbot());
        m.register(new BreachSwap());
        m.register(new InstaCart());
        m.register(new LungeSwap());
        m.register(new PearlCatch());
        m.register(new AutoAggroPearl());
        m.register(new Reach());
        m.register(new SpearMaceDTap());
        m.register(new TriggerBot());

        // ---- Visuals ----
        m.register(new ESP());
        m.register(new Tracers());
        m.register(new NameTags());
        m.register(new Chams());
        m.register(new Fullbright());
        m.register(new Freecam());
        m.register(new HurtCam());
        m.register(new ItemESP());
        m.register(new CustomVisuals());

        // ---- Misc ----
        m.register(new AutoDHand());
        m.register(new AutoTool());
        m.register(new AutoWalk());
        m.register(new Blink());
        m.register(new Bypass());
        m.register(new FastPlace());
        m.register(new FakeLag());
        m.register(new XRay());

        // ---- Blatant ----
        m.register(new AnchorMacro());
        m.register(new AutoArmor());
        m.register(new BackTrack());
        m.register(new ChestStealer());
        m.register(new Criticals());
        m.register(new Fly());
        m.register(new HitFlick());
        m.register(new Jesus());
        m.register(new KillAura());
        m.register(new NoFall());
        m.register(new NoSlow());
        m.register(new Nuker());
        m.register(new SilentAim());
        m.register(new Speed());
        m.register(new STap());
        m.register(new Timer());
        m.register(new Velocity());
        m.register(new WTap());

        // ---- Donut ----
        m.register(new BlockESP());
        m.register(new BaseFinderModule());
        m.register(new StaffDetector());
        m.register(new AutoOreMiner());
    }
}
