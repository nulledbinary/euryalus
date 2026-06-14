package gg.euryalus.plugin;

import gg.euryalus.Euryalus;
import gg.euryalus.command.CommandManager;
import gg.euryalus.config.ConfigFile;
import gg.euryalus.service.ServiceRegistry;
import gg.euryalus.terminable.CompositeTerminable;
import gg.euryalus.terminable.TerminableConsumer;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;

/**
 * The base class for every Euryalus-powered plugin &mdash; extend this instead of
 * {@link JavaPlugin}.
 *
 * <p>It wires up the per-plugin {@link ModuleManager}, {@link CommandManager} and a
 * {@link CompositeTerminable} registry, and exposes the shared services. Subclasses
 * override the {@link #load()}, {@link #enable()} and {@link #disable()} hooks rather
 * than the {@code onX} methods, which are sealed to guarantee the framework wiring runs.</p>
 *
 * <pre>{@code
 * public final class MyPlugin extends EuryalusPlugin {
 *     protected void enable() {
 *         modules().register(new ShopModule());
 *         commands().register(CommandSpec.create("shop")
 *             .handler(ctx -> new ShopMenu().open(ctx.player()))
 *             .build());
 *     }
 * }
 * }</pre>
 */
public abstract class EuryalusPlugin extends JavaPlugin implements TerminableConsumer {

    private CompositeTerminable terminables;
    private ModuleManager moduleManager;
    private CommandManager commandManager;

    @Override
    public final void onLoad() {
        this.terminables = CompositeTerminable.create();
        this.moduleManager = new ModuleManager(this);
        this.commandManager = new CommandManager(this);
        load();
    }

    @Override
    public final void onEnable() {
        enable();
        this.moduleManager.enableAll();
        // Commands queued during enable()/module enable are committed here.
        this.commandManager.bridge();
    }

    @Override
    public final void onDisable() {
        disable();
        this.moduleManager.close();
        this.terminables.closeSilently();
    }

    /** Called during plugin load, before any plugin is enabled. Optional override. */
    protected void load() {
    }

    /** Called when the plugin enables. Register modules, commands and services here. */
    protected void enable() {
    }

    /** Called when the plugin disables, before bound terminables are released. */
    protected void disable() {
    }

    @NotNull
    @Override
    public <T extends AutoCloseable> T bind(@NotNull T terminable) {
        return this.terminables.bind(terminable);
    }

    /** @return this plugin's module manager */
    @NotNull
    public ModuleManager modules() {
        return this.moduleManager;
    }

    /** @return this plugin's command manager */
    @NotNull
    public CommandManager commands() {
        return this.commandManager;
    }

    /** @return the server-wide service registry */
    @NotNull
    public ServiceRegistry services() {
        return Euryalus.services();
    }

    /**
     * Loads (creating if needed) a YAML config from this plugin's data folder.
     *
     * @param fileName the file name, e.g. {@code "config.yml"}
     * @return the managed config
     */
    @NotNull
    public ConfigFile config(@NotNull String fileName) {
        return ConfigFile.of(this, fileName);
    }
}
