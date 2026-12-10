package dev.basefinder.modules.donut;

import dev.basefinder.core.Category;
import dev.basefinder.core.EventManager;
import dev.basefinder.core.Module;
import dev.basefinder.core.NotificationManager;
import dev.basefinder.core.settings.BooleanSetting;
import dev.basefinder.core.settings.NumberSetting;
import dev.basefinder.core.settings.StringSetting;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.text.Text;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;

/**
 * Staff Detector (DonutSMP helper): monitors a USER-SUPPLIED name list and
 * alerts when those players join or appear in the tab list. It NEVER claims
 * someone is staff — detections are "monitored player seen", nothing more.
 */
public class StaffDetector extends Module {

    public final StringSetting names = add(new StringSetting("Monitored Names",
            "Comma separated player names to watch", ""));
    public final BooleanSetting onJoin = add(new BooleanSetting("On Join", "Alert when a monitored player joins", true));
    public final BooleanSetting onTab = add(new BooleanSetting("Tab Poll", "Periodically check the tab list", true));
    public final NumberSetting pollSeconds = add(new NumberSetting("Poll Interval", "Seconds between tab checks", 5, 1, 30, 1));
    public final BooleanSetting playSound = add(new BooleanSetting("Sound", "Play chime on detection", true));

    private final Deque<String> history = new ArrayDeque<>(); // "name|time"
    private final java.util.Set<String> seenThisSession = new java.util.HashSet<>();
    private long lastPoll;

    public StaffDetector() {
        super("Staff Detector", Category.DONUT,
                "Alerts when players from your custom list join or appear in tab. " +
                "Detections are unverified: a monitored name is NOT proof of staff.");
    }

    @Override
    protected void onEnable() {
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> onWorldJoin());
        EventManager.get().register(EventManager.TickEvent.class, e -> tick(e.client()));
    }

    @Override
    protected void onDisable() {
        // Tick listener intentionally kept cheap; state resets on next enable.
        seenThisSession.clear();
    }

    private void onWorldJoin() {
        seenThisSession.clear();
        if (mc.getNetworkHandler() != null && mc.player != null) {
            checkName(mc.player.getName().getString(), false);
        }
    }

    private void tick(net.minecraft.client.MinecraftClient client) {
        if (!isEnabled() || client.getNetworkHandler() == null) return;
        if (!onTab.get()) return;
        long now = System.currentTimeMillis();
        if (now - lastPoll < (long) (pollSeconds.get() * 1000L)) return;
        lastPoll = now;
        for (PlayerListEntry e : client.getNetworkHandler().getPlayerList()) {
            if (e.getProfile() != null) checkName(e.getProfile().getName(), false);
        }
    }

    /** Public hook used by chat mixin for join messages. */
    public void onJoinMessage(String playerName) {
        if (onJoin.get()) checkName(playerName, true);
    }

    private void checkName(String rawName, boolean viaJoinMsg) {
        if (rawName == null) return;
        String name = rawName.toLowerCase(Locale.ROOT);
        List<String> watch = parseList(names.get());
        if (watch.isEmpty()) return;
        boolean matched = false;
        for (String w : watch) if (w.equalsIgnoreCase(name)) { matched = true; break; }
        if (!matched) return;
        if (seenThisSession.contains(name) && !viaJoinMsg) return;
        seenThisSession.add(name);
        history.addFirst(rawName + "|" + System.currentTimeMillis());
        while (history.size() > 100) history.removeLast();
        NotificationManager.get().staff("Monitored Player",
                "'" + rawName + "' " + (viaJoinMsg ? "joined the server" : "is online")
                        + " (unverified - listed by you, not confirmed staff)");
    }

    public static List<String> parseList(String s) {
        List<String> out = new ArrayList<>();
        for (String t : s.split(",")) {
            String x = t.trim();
            if (!x.isEmpty()) out.add(x);
        }
        return out;
    }

    public List<String> getHistory() { return new ArrayList<>(history); }
}
