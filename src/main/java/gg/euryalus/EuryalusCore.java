package gg.euryalus;

import gg.euryalus.command.CommandContext;
import gg.euryalus.command.CommandSpec;
import gg.euryalus.menu.MenuListener;
import gg.euryalus.plugin.EuryalusPlugin;
import gg.euryalus.service.ServiceRegistry;
import gg.euryalus.text.Text;
import org.bukkit.Bukkit;

/**
 * The core plugin.
 *
 * <p>It is itself an {@link EuryalusPlugin}: it owns the server-wide
 * {@link ServiceRegistry}, publishes the {@link Euryalus} facade, registers the global
 * menu listener and exposes the {@code /euryalus} diagnostic command. Everything else
 * a downstream plugin needs is reached through the framework, not through this class
 * directly.</p>
 */
public final class EuryalusCore extends EuryalusPlugin {

    private final ServiceRegistry serviceRegistry = new ServiceRegistry();

    @Override
    protected void load() {
        // Publish the facade as early as possible so dependent plugins loading after us
        // (the core is a STARTUP plugin) can already see it.
        Euryalus.bootstrap(this, this.serviceRegistry);
    }

    @Override
    protected void enable() {
        Bukkit.getPluginManager().registerEvents(new MenuListener(), this);
        registerCoreCommand();
        getSLF4JLogger().info("Euryalus core enabled (v{}).", getPluginMeta().getVersion());
    }

    @Override
    protected void disable() {
        this.serviceRegistry.clear();
        Euryalus.shutdown();
    }

    private void registerCoreCommand() {
        commands().register(CommandSpec.create("euryalus")
                .description("Euryalus core diagnostics")
                .aliases("eury")
                .permission("euryalus.command")
                .handler(this::sendInfo)
                .subcommand(CommandSpec.create("info")
                        .description("Show core status")
                        .handler(this::sendInfo)
                        .build())
                .subcommand(CommandSpec.create("services")
                        .description("List registered services")
                        .permission("euryalus.command.services")
                        .handler(this::sendServices)
                        .build())
                .build());
    }

    private void sendInfo(CommandContext ctx) {
        ctx.reply("<gradient:#8a2be2:#00bfff><bold>Euryalus</bold></gradient> <gray>v<white><version>",
                Text.placeholder("version", getPluginMeta().getVersion()));
        ctx.reply("<dark_gray>› <gray>Server: <white><server>",
                Text.placeholder("server", Bukkit.getMinecraftVersion()));
        ctx.reply("<dark_gray>› <gray>Registered services: <white><count>",
                Text.placeholder("count", this.serviceRegistry.registered().size()));
    }

    private void sendServices(CommandContext ctx) {
        if (this.serviceRegistry.registered().isEmpty()) {
            ctx.reply("<gray>No services are registered.");
            return;
        }
        ctx.reply("<gray>Registered services <dark_gray>(<white><count><dark_gray>):",
                Text.placeholder("count", this.serviceRegistry.registered().size()));
        for (Class<?> type : this.serviceRegistry.registered()) {
            ctx.reply("<dark_gray>› <aqua><name>", Text.placeholder("name", type.getName()));
        }
    }

    /**
     * @return the server-wide service registry (also available via {@link Euryalus#services()})
     */
    public ServiceRegistry serviceRegistry() {
        return this.serviceRegistry;
    }
}
