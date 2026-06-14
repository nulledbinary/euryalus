package gg.euryalus.event;

import gg.euryalus.Euryalus;
import org.bukkit.Bukkit;
import org.bukkit.event.Event;
import org.bukkit.event.EventPriority;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

/**
 * Functional, filterable event handling.
 *
 * <p>Instead of writing a {@code Listener} class with {@code @EventHandler} methods,
 * subscribe inline and bind the result to your module so it cleans itself up:</p>
 *
 * <pre>{@code
 * Events.subscribe(PlayerJoinEvent.class)
 *       .filter(e -> !e.getPlayer().hasPlayedBefore())
 *       .handler(e -> e.getPlayer().sendMessage("Welcome!"))
 *       .bindWith(this); // 'this' being a module / plugin
 * }</pre>
 */
public final class Events {

    private Events() {
    }

    /**
     * Begins a subscription at {@link EventPriority#NORMAL} priority.
     *
     * @param eventClass the event type to listen for
     * @param <T>        the event type
     * @return a fluent builder
     */
    @NotNull
    public static <T extends Event> SubscriptionBuilder<T> subscribe(@NotNull Class<T> eventClass) {
        return subscribe(eventClass, EventPriority.NORMAL);
    }

    /**
     * Begins a subscription at the given priority.
     *
     * @param eventClass the event type to listen for
     * @param priority   the handler priority
     * @param <T>        the event type
     * @return a fluent builder
     */
    @NotNull
    public static <T extends Event> SubscriptionBuilder<T> subscribe(@NotNull Class<T> eventClass,
                                                                     @NotNull EventPriority priority) {
        return new SubscriptionBuilder<>(Euryalus.plugin(), eventClass, priority);
    }

    /**
     * Begins a subscription registered under a specific plugin (rather than the core).
     *
     * @param plugin     the owning plugin
     * @param eventClass the event type to listen for
     * @param priority   the handler priority
     * @param <T>        the event type
     * @return a fluent builder
     */
    @NotNull
    public static <T extends Event> SubscriptionBuilder<T> subscribe(@NotNull Plugin plugin,
                                                                     @NotNull Class<T> eventClass,
                                                                     @NotNull EventPriority priority) {
        return new SubscriptionBuilder<>(plugin, eventClass, priority);
    }

    /**
     * Fires an event through the server's plugin manager.
     *
     * @param event the event to call
     * @param <T>   the event type
     * @return the same event, after all handlers have run
     */
    @NotNull
    public static <T extends Event> T call(@NotNull T event) {
        Bukkit.getPluginManager().callEvent(event);
        return event;
    }
}
