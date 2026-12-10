package dev.basefinder.core;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Lightweight event bus. Events are delivered synchronously on the calling
 * thread (client thread for tick/render/packet events).
 */
public final class EventManager {
    private static EventManager instance;
    public static EventManager get() { return instance; }

    /** Marker for events. */
    public interface Event {}

    /** Cancellable event. */
    public interface CancellableEvent extends Event {
        boolean isCancelled();
        void setCancelled(boolean cancelled);
    }

    @FunctionalInterface
    public interface Listener<T extends Event> {
        void handle(T event);
    }

    // ---- built-in events ----
    public record TickEvent(MinecraftClient client) implements Event {}

    public static final class RenderWorldEvent implements Event {
        public final net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext context;
        public RenderWorldEvent(net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext ctx) {
            this.context = ctx;
        }
    }

    public static final class PacketEvent implements CancellableEvent {
        public enum Direction { INCOMING, OUTGOING }
        private final net.minecraft.network.packet.Packet<?> packet;
        private final Direction direction;
        private boolean cancelled;
        public PacketEvent(net.minecraft.network.packet.Packet<?> packet, Direction d) {
            this.packet = packet; this.direction = d;
        }
        public net.minecraft.network.packet.Packet<?> packet() { return packet; }
        public Direction direction() { return direction; }
        public boolean isCancelled() { return cancelled; }
        public void setCancelled(boolean c) { this.cancelled = c; }
    }

    public static final class MouseScrollEvent implements Event {
        public double amount;
        public MouseScrollEvent(double amount) { this.amount = amount; }
    }

    private final List<Registration<?>> registrations = new CopyOnWriteArrayList<>();

    private record Registration<T extends Event>(Class<T> type, Listener<T> listener) {}

    private EventManager() {}

    public static void init() {
        instance = new EventManager();
        ClientTickEvents.END_CLIENT_TICK.register(client ->
                instance.post(new TickEvent(client)));
        net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.AFTER_ENTITIES.register(ctx ->
                instance.post(new RenderWorldEvent(ctx)));
        net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback.EVENT.register((ctx, tick) ->
                dev.basefinder.ui.hud.HUDManager.get().render(ctx));
        net.fabricmc.fabric.api.networking.v1.PacketSentEvents.PLAYER_QUEUE.register((client, networkHandler, packet, callback) -> {
            PacketEvent e = new PacketEvent(packet, PacketEvent.Direction.OUTGOING);
            instance.post(e);
            return e.isCancelled() ? null : callback;
        });
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.CLIENT_STOPPING.register(client ->
                dev.basefinder.config.ConfigManager.get().saveNow());
    }

    public <T extends Event> void register(Class<T> type, Listener<T> listener) {
        registrations.add(new Registration<>(type, listener));
    }

    @SuppressWarnings("unchecked")
    public void post(Event event) {
        for (Registration<?> r : registrations) {
            if (r.type().isInstance(event)) {
                try {
                    ((Listener<Event>) r.listener()).handle(event);
                } catch (Throwable t) {
                    dev.basefinder.BaseFinderClient.LOGGER
                            .warn("Listener error for {}: {}", event.getClass().getSimpleName(), t.toString());
                }
            }
        }
    }
}
