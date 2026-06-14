package gg.euryalus.plugin;

import gg.euryalus.terminable.CompositeTerminable;
import gg.euryalus.terminable.TerminableConsumer;
import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;

/**
 * Convenience base class for {@link Module}s.
 *
 * <p>Implements {@link TerminableConsumer}, so anything bound inside the module
 * (event subscriptions, scheduled tasks, …) is closed when the module is disabled.
 * It also exposes the owning {@link EuryalusPlugin} and a logger for ergonomics.</p>
 */
public abstract class AbstractModule implements Module, TerminableConsumer {

    private EuryalusPlugin plugin;
    private CompositeTerminable terminables;

    /** Wired up by {@link ModuleManager} immediately after construction. */
    final void attach(@NotNull EuryalusPlugin plugin) {
        this.plugin = plugin;
        this.terminables = CompositeTerminable.create();
    }

    /** Closes everything bound to the module. Called by {@link ModuleManager}. */
    final void release() {
        if (this.terminables != null) {
            this.terminables.closeSilently();
        }
    }

    /**
     * @return the plugin that owns this module
     */
    @NotNull
    protected final EuryalusPlugin plugin() {
        return this.plugin;
    }

    /**
     * @return the owning plugin's logger
     */
    @NotNull
    protected final Logger logger() {
        return this.plugin.getSLF4JLogger();
    }

    @NotNull
    @Override
    public <T extends AutoCloseable> T bind(@NotNull T terminable) {
        return this.terminables.bind(terminable);
    }
}
