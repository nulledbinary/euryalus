package gg.euryalus.event;

import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.EventPriority;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.BiPredicate;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Fluent builder for an {@link EventSubscription}. Obtain one from
 * {@link Events#subscribe(Class)}.
 *
 * @param <T> the event type
 */
public final class SubscriptionBuilder<T extends Event> {

    private final Plugin plugin;
    private final Class<T> eventClass;
    private final EventPriority priority;

    private boolean ignoreCancelled;
    private final List<Predicate<T>> filters = new ArrayList<>();
    private final List<BiPredicate<EventSubscription<T>, T>> expiryTests = new ArrayList<>();
    private long callLimit = 0;

    SubscriptionBuilder(Plugin plugin, Class<T> eventClass, EventPriority priority) {
        this.plugin = plugin;
        this.eventClass = eventClass;
        this.priority = priority;
    }

    /**
     * Skips the handler unless the predicate passes. Multiple filters are ANDed.
     *
     * @param predicate the test the event must pass
     * @return this builder
     */
    @NotNull
    public SubscriptionBuilder<T> filter(@NotNull Predicate<T> predicate) {
        this.filters.add(predicate);
        return this;
    }

    /**
     * Ignores events that have already been cancelled by an earlier handler. Only
     * meaningful for {@link Cancellable} events.
     *
     * @return this builder
     */
    @NotNull
    public SubscriptionBuilder<T> ignoreCancelled() {
        this.ignoreCancelled = true;
        return this;
    }

    /**
     * Unregisters the subscription automatically once it has fired {@code count} times.
     *
     * @param count the number of invocations to allow
     * @return this builder
     */
    @NotNull
    public SubscriptionBuilder<T> expireAfter(long count) {
        this.callLimit = count;
        return this;
    }

    /**
     * Unregisters the subscription the first time the predicate matches, before the
     * handler runs for that event.
     *
     * @param predicate the expiry test
     * @return this builder
     */
    @NotNull
    public SubscriptionBuilder<T> expireWhen(@NotNull Predicate<T> predicate) {
        this.expiryTests.add((sub, event) -> predicate.test(event));
        return this;
    }

    /**
     * Registers a handler that also receives its own subscription, so it can
     * unregister itself or inspect its call count.
     *
     * @param handler the handler
     * @return the live, registered subscription
     */
    @NotNull
    public EventSubscription<T> biHandler(@NotNull BiConsumer<EventSubscription<T>, ? super T> handler) {
        EventSubscription<T> subscription = new EventSubscription<>(
                this.plugin, this.eventClass, this.priority, this.ignoreCancelled,
                List.copyOf(this.filters), List.copyOf(this.expiryTests), handler, this.callLimit);
        subscription.register();
        return subscription;
    }

    /**
     * Registers the handler and returns the live subscription.
     *
     * @param handler the handler
     * @return the live, registered subscription
     */
    @NotNull
    public EventSubscription<T> handler(@NotNull Consumer<? super T> handler) {
        return biHandler((sub, event) -> handler.accept(event));
    }
}
