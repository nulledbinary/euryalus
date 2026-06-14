package gg.euryalus.service;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A small, type-keyed registry of singleton services &mdash; Euryalus' lightweight
 * answer to dependency injection.
 *
 * <p>Modules and plugins register the services they expose (a data store, a manager,
 * an economy hook, …) keyed by an interface or class, and any other consumer can look
 * them up without reaching for static singletons or hard module references.</p>
 *
 * <pre>{@code
 * registry.register(EconomyService.class, new VaultEconomyService());
 * EconomyService economy = registry.require(EconomyService.class);
 * }</pre>
 *
 * <p>All operations are thread-safe.</p>
 */
public final class ServiceRegistry {

    private final Map<Class<?>, Object> services = new ConcurrentHashMap<>();

    /**
     * Registers a service under an explicit key type.
     *
     * @param type     the key the service is looked up by (usually an interface)
     * @param instance the service instance
     * @param <T>      the service type
     * @return the registered instance
     */
    @NotNull
    public <T> T register(@NotNull Class<T> type, @NotNull T instance) {
        this.services.put(type, instance);
        return instance;
    }

    /**
     * Registers a service under its own runtime class.
     *
     * @param instance the service instance
     * @param <T>      the service type
     * @return the registered instance
     */
    @NotNull
    @SuppressWarnings("unchecked")
    public <T> T register(@NotNull T instance) {
        this.services.put(instance.getClass(), instance);
        return instance;
    }

    /**
     * Looks up a service.
     *
     * @param type the key type
     * @param <T>  the service type
     * @return an optional containing the service if present
     */
    @NotNull
    public <T> Optional<T> get(@NotNull Class<T> type) {
        return Optional.ofNullable(getOrNull(type));
    }

    /**
     * Looks up a service, returning {@code null} if it is not registered.
     *
     * @param type the key type
     * @param <T>  the service type
     * @return the service, or {@code null}
     */
    @Nullable
    @SuppressWarnings("unchecked")
    public <T> T getOrNull(@NotNull Class<T> type) {
        return (T) this.services.get(type);
    }

    /**
     * Looks up a service that must be present.
     *
     * @param type the key type
     * @param <T>  the service type
     * @return the service
     * @throws IllegalStateException if no service is registered under {@code type}
     */
    @NotNull
    public <T> T require(@NotNull Class<T> type) {
        T service = getOrNull(type);
        if (service == null) {
            throw new IllegalStateException("No service registered for " + type.getName());
        }
        return service;
    }

    /**
     * @param type the key type
     * @return {@code true} if a service is registered under {@code type}
     */
    public boolean isRegistered(@NotNull Class<?> type) {
        return this.services.containsKey(type);
    }

    /**
     * Removes a service.
     *
     * @param type the key type
     * @param <T>  the service type
     * @return the removed service, or {@code null} if none was registered
     */
    @Nullable
    @SuppressWarnings("unchecked")
    public <T> T unregister(@NotNull Class<T> type) {
        return (T) this.services.remove(type);
    }

    /**
     * @return an immutable view of every registered service key
     */
    @NotNull
    public Set<Class<?>> registered() {
        return Collections.unmodifiableSet(this.services.keySet());
    }

    /** Removes every registered service. */
    public void clear() {
        this.services.clear();
    }
}
