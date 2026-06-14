package gg.euryalus.plugin;

import org.jetbrains.annotations.NotNull;

/**
 * A self-contained feature within a plugin, with its own lifecycle hooks.
 *
 * <p>Splitting a plugin into modules keeps features isolated: each one is enabled and
 * disabled in order by the {@link ModuleManager}, and any resources it binds are
 * released automatically when it shuts down. Most modules should extend
 * {@link AbstractModule} rather than implement this interface directly.</p>
 */
public interface Module {

    /**
     * @return a human-readable name for logging; defaults to the simple class name
     */
    @NotNull
    default String name() {
        return getClass().getSimpleName();
    }

    /**
     * Called once, when the module is registered, before any module is enabled.
     * Use this for cheap setup that other modules' {@link #onEnable()} may depend on.
     */
    default void onLoad() {
    }

    /**
     * Called when the module is enabled. Register listeners, commands and tasks here.
     */
    void onEnable();

    /**
     * Called when the module is disabled, in reverse registration order. Bound
     * {@link gg.euryalus.terminable.Terminable terminables} are closed automatically
     * afterwards, so this is only for logic the framework can't clean up for you.
     */
    default void onDisable() {
    }
}
