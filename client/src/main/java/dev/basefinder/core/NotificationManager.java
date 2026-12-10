package dev.basefinder.core;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * Centralized notification system. Notifications render as animated toasts on
 * the right side of the screen (below vanilla area) and optionally chat/log.
 * Categories can be toggled individually via settings.
 */
public final class NotificationManager {
    private static NotificationManager instance;
    public static NotificationManager get() { return instance; }

    public enum Type { INFO, SUCCESS, WARNING, DANGER, MODULE, WAYPOINT }

    public static final class Note {
        public final Type type;
        public final String title;
        public final String message;
        public final long time = System.currentTimeMillis();

        Note(Type type, String title, String message) {
            this.type = type; this.title = title; this.message = message;
        }
    }

    private final Deque<Note> queue = new ArrayDeque<>();
    private final List<Note> active = new ArrayList<>();
    private static final int MAX_ACTIVE = 5;

    // Settings container (persisted like modules)
    private final SettingContainer settings = new SettingContainer("notifications") {};
    private final dev.basefinder.core.settings.BooleanSetting chatMirror =
            new dev.basefinder.core.settings.BooleanSetting("Chat Mirror", "Also print notifications in chat", false);
    private final dev.basefinder.core.settings.BooleanSetting soundOn =
            new dev.basefinder.core.settings.BooleanSetting("Sound", "Play a soft chime for important alerts", false);
    private final dev.basefinder.core.settings.NumberSetting duration =
            new dev.basefinder.core.settings.NumberSetting("Duration", "Seconds each notification stays visible", 4, 1, 10, 0.5);
    private final dev.basefinder.core.settings.BooleanSetting catBase =
            new dev.basefinder.core.settings.BooleanSetting("Bases", "Show base-related notifications", true);
    private final dev.basefinder.core.settings.BooleanSetting catBlocks =
            new dev.basefinder.core.settings.BooleanSetting("Blocks", "Show block detections", true);
    private final dev.basefinder.core.settings.BooleanSetting catPlayers =
            new dev.basefinder.core.settings.BooleanSetting("Players", "Show player detections", true);
    private final dev.basefinder.core.settings.BooleanSetting catStaff =
            new dev.basefinder.core.settings.BooleanSetting("Staff", "Show monitored-player alerts", true);
    private final dev.basefinder.core.settings.BooleanSetting catWaypoints =
            new dev.basefinder.core.settings.BooleanSetting("Waypoints", "Show waypoint notifications", true);
    private final dev.basefinder.core.settings.BooleanSetting catModules =
            new dev.basefinder.core.settings.BooleanSetting("Modules", "Show module on/off messages", true);
    private final dev.basefinder.core.settings.BooleanSetting catErrors =
            new dev.basefinder.core.settings.BooleanSetting("Errors", "Show error notifications", true);

    private NotificationManager() {
        settings.getSettings().add(chatMirror);
        settings.getSettings().add(soundOn);
        settings.getSettings().add(duration);
        settings.getSettings().add(catBase);
        settings.getSettings().add(catBlocks);
        settings.getSettings().add(catPlayers);
        settings.getSettings().add(catStaff);
        settings.getSettings().add(catWaypoints);
        settings.getSettings().add(catModules);
        settings.getSettings().add(catErrors);
    }

    public static void init() { instance = new NotificationManager(); }

    public SettingContainer settings() { return settings; }
    public List<Note> active() { return active; }
    public double durationSec() { return duration.get(); }

    public void info(String title, String msg) { push(Type.INFO, catModules, title, msg, false); }
    public void success(String title, String msg) { push(Type.SUCCESS, catModules, title, msg, false); }
    public void warn(String title, String msg) { push(Type.WARNING, catErrors, title, msg, true); }
    public void error(String title, String msg) { push(Type.DANGER, catErrors, title, msg, true); }
    public void base(String title, String msg) { push(Type.SUCCESS, catBase, title, msg, true); }
    public void block(String title, String msg) { push(Type.INFO, catBlocks, title, msg, false); }
    public void player(String title, String msg) { push(Type.INFO, catPlayers, title, msg, false); }
    public void staff(String title, String msg) { push(Type.DANGER, catStaff, title, msg, true); }
    public void waypoint(String title, String msg) { push(Type.INFO, catWaypoints, title, msg, false); }

    private void push(Type type, dev.basefinder.core.settings.BooleanSetting category,
                      String title, String msg, boolean important) {
        if (!category.get()) return;
        Note n = new Note(type, title, msg);
        synchronized (queue) { queue.addLast(n); }
        if (chatMirror.get()) {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc.player != null) {
                mc.player.sendMessage(Text.literal("§8[§3" + title + "§8] §7" + msg), true);
            }
        }
        if (important && soundOn.get()) {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc.getSoundManager() != null) {
                mc.getSoundManager().play(PositionedSoundInstance.master(
                        SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), SoundCategory.MASTER, 1.2f, 0.9f));
            }
        }
    }

    /** Called once per client tick from the tick dispatcher. */
    public void tick() {
        long now = System.currentTimeMillis();
        long durMs = (long) (duration.get() * 1000L);
        active.removeIf(n -> now - n.time > durMs);
        synchronized (queue) {
            while (!queue.isEmpty() && active.size() < MAX_ACTIVE) {
                active.add(queue.removeFirst());
            }
            // drop overflow silently to avoid unbounded memory
            while (queue.size() > 64) queue.removeLast();
        }
    }

    public int colorFor(Type t) {
        return switch (t) {
            case INFO -> 0xFF3E8BFF;
            case SUCCESS -> 0xFF4ADE80;
            case WARNING -> 0xFFFACC15;
            case DANGER -> 0xFFEF4444;
            case MODULE -> 0xFF7FB4FF;
            case WAYPOINT -> 0xFFC084FC;
        };
    }
}
