package gg.euryalus;

import gg.euryalus.service.ServiceRegistry;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

/**
 * Static entry point to the Euryalus core.
 *
 * <p>Downstream plugins reach the shared {@link ServiceRegistry} and the core plugin
 * instance through here, without holding a hard reference to {@link EuryalusCore}:</p>
 *
 * <pre>{@code
 * Euryalus.services().register(EconomyService.class, new MyEconomy());
 * EconomyService economy = Euryalus.services().require(EconomyService.class);
 * }</pre>
 *
 * <p>The facade is populated while the core enables and torn down when it disables, so
 * it is only valid between those points. Because the core is a {@code STARTUP} plugin
 * that everything else depends on, that window covers the entire lifetime of any
 * dependent plugin.</p>
 */
public final class Euryalus {

    private static EuryalusCore core;
    private static ServiceRegistry services;

    private Euryalus() {
    }

    static void bootstrap(@NotNull EuryalusCore core, @NotNull ServiceRegistry services) {
        Euryalus.core = core;
        Euryalus.services = services;
    }

    static void shutdown() {
        Euryalus.core = null;
        Euryalus.services = null;
    }

    /**
     * @return {@code true} if the core is enabled and the facade is usable
     */
    public static boolean isAvailable() {
        return core != null;
    }

    /**
     * @return the core plugin instance
     * @throws IllegalStateException if the core is not enabled
     */
    @NotNull
    public static EuryalusCore core() {
        ensureAvailable();
        return core;
    }

    /**
     * @return the core plugin as a Bukkit {@link Plugin} (used to own tasks and listeners)
     * @throws IllegalStateException if the core is not enabled
     */
    @NotNull
    public static Plugin plugin() {
        ensureAvailable();
        return core;
    }

    /**
     * @return the server-wide service registry
     * @throws IllegalStateException if the core is not enabled
     */
    @NotNull
    public static ServiceRegistry services() {
        ensureAvailable();
        return services;
    }

    private static void ensureAvailable() {
        if (core == null) {
            throw new IllegalStateException(
                    "Euryalus core is not enabled. Did you forget 'depend: [Euryalus]' in your plugin.yml?");
        }
    }
}
