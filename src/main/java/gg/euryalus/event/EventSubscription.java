package gg.euryalus.event;

import gg.euryalus.terminable.Terminable;
import org.bukkit.Bukkit;
import org.bukkit.event.Event;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.plugin.EventExecutor;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.BiPredicate;
import java.util.function.Predicate;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/**
 * A live, registered event handler created through {@link Events}. It is a
 * {@link Terminable}: closing it unregisters the handler from Bukkit, and binding it
 * to a module makes that automatic.
 *
 * @param <T> the event type handled
 */
public final class EventSubscription<T extends Event> implements Terminable, Listener, EventExecutor {

    private final Plugin plugin;
    private final Class<T> eventClass;
    private final EventPriority priority;
    private final boolean ignoreCancelled;
    private final List<Predicate<T>> filters;
    private final List<BiPredicate<EventSubscription<T>, T>> expiryTests;
    private final BiConsumer<EventSubscription<T>, ? super T> handler;
    private final long callLimit;

    private final AtomicLong callCount = new AtomicLong();
    private final AtomicBoolean active = new AtomicBoolean(false);

    EventSubscription(Plugin plugin,
                      Class<T> eventClass,
                      EventPriority priority,
                      boolean ignoreCancelled,
                      List<Predicate<T>> filters,
                      List<BiPredicate<EventSubscription<T>, T>> expiryTests,
                      BiConsumer<EventSubscription<T>, ? super T> handler,
                      long callLimit) {
        this.plugin = plugin;
        this.eventClass = eventClass;
        this.priority = priority;
        this.ignoreCancelled = ignoreCancelled;
        this.filters = filters;
        this.expiryTests = expiryTests;
        this.handler = handler;
        this.callLimit = callLimit;
    }

    void register() {
        if (this.active.compareAndSet(false, true)) {
            Bukkit.getPluginManager().registerEvent(
                    this.eventClass, this, this.priority, this, this.plugin, this.ignoreCancelled);
        }
    }

    @Override
    public void execute(@NotNull Listener listener, @NotNull Event event) {
        if (!this.active.get() || !this.eventClass.isInstance(event)) {
            return;
        }
        T typed = this.eventClass.cast(event);

        // Expiry tests run before the handler so a subscription can bow out cleanly.
        for (BiPredicate<EventSubscription<T>, T> test : this.expiryTests) {
            if (test.test(this, typed)) {
                closeSilently();
                return;
            }
        }
        for (Predicate<T> filter : this.filters) {
            if (!filter.test(typed)) {
                return;
            }
        }

        try {
            this.handler.accept(this, typed);
        } catch (Throwable t) {
            this.plugin.getSLF4JLogger().error(
                    "Handler for {} threw an exception", this.eventClass.getSimpleName(), t);
        }

        if (this.callLimit > 0 && this.callCount.incrementAndGet() >= this.callLimit) {
            closeSilently();
        }
    }

    /** @return how many times the handler has been invoked */
    public long callCount() {
        return this.callCount.get();
    }

    /** @return the event type this subscription handles */
    @NotNull
    public Class<T> eventClass() {
        return this.eventClass;
    }

    @Override
    public void close() {
        if (this.active.compareAndSet(true, false)) {
            HandlerList.unregisterAll(this);
        }
    }

    @Override
    public boolean isClosed() {
        return !this.active.get();
    }
}
