package gg.euryalus;

import gg.euryalus.command.CommandContext;
import gg.euryalus.command.CommandSpec;
import gg.euryalus.menu.MenuListener;
import gg.euryalus.module.PluginVisibilityModule;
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

    /**
     * The server brand the core is hard-coupled to. The Euryalus server fork reports this from
     * {@code ServerBuildInfo.brandName()} (see the fork's {@code ServerBuildInfoImpl} /
     * {@code build.gradle.kts} manifest), which surfaces through
     * {@link org.bukkit.Server#getName()}. The two halves of the coupling must agree on this exact
     * string: the server refuses to boot without a plugin named {@code Euryalus}, and the core
     * refuses to run on anything that is not the {@code Euryalus} fork.
     */
    private static final String REQUIRED_SERVER_BRAND = "Euryalus";

    private final ServiceRegistry serviceRegistry = new ServiceRegistry();
    private boolean foreignServer;

    @Override
    protected void load() {
        // Hard-coupling: bail out immediately on a foreign server, before publishing the facade
        // or bootstrapping anything. The core is meaningless (and unsupported) off the Euryalus
        // fork, so we tear the server down rather than limp along in a half-initialised state.
        if (!isEuryalusServer()) {
            this.foreignServer = true;
            getSLF4JLogger().error("================================================================");
            getSLF4JLogger().error(" Euryalus core requires the Euryalus server software.");
            getSLF4JLogger().error(" Detected server brand: '{}' (expected '{}').",
                    Bukkit.getServer().getName(), REQUIRED_SERVER_BRAND);
            getSLF4JLogger().error(" Refusing to start and shutting the server down.");
            getSLF4JLogger().error("================================================================");
            Bukkit.shutdown();
            return;
        }
        // Publish the facade as early as possible so dependent plugins loading after us
        // (the core is a STARTUP plugin) can already see it.
        Euryalus.bootstrap(this, this.serviceRegistry);
    }

    @Override
    protected void enable() {
        if (this.foreignServer) {
            // load() already requested shutdown; do no further wiring on a server we're tearing down.
            return;
        }
        Bukkit.getPluginManager().registerEvents(new MenuListener(), this);
        registerCoreCommand();
        // Keep the Euryalus stack out of /plugins, /pl and /version <plugin> for non-staff.
        modules().register(new PluginVisibilityModule());
        getSLF4JLogger().info("Euryalus core enabled (v{}).", getPluginMeta().getVersion());
    }

    /**
     * @return {@code true} if the running server is the Euryalus fork. Matches against the server
     *     brand ({@link org.bukkit.Server#getName()}) and the full version message so the check
     *     holds whether the brand surfaces as the mod name or only in the version string.
     */
    private boolean isEuryalusServer() {
        String brand = Bukkit.getServer().getName();
        if (brand != null && brand.equalsIgnoreCase(REQUIRED_SERVER_BRAND)) {
            return true;
        }
        // Fall back to the version banner ("This server is running <brand> version ..."). This is
        // a static Bukkit helper (not on the Server interface) and is itself derived from the brand.
        String versionMessage = Bukkit.getVersionMessage();
        return versionMessage != null
                && versionMessage.toLowerCase(java.util.Locale.ROOT)
                        .contains(REQUIRED_SERVER_BRAND.toLowerCase(java.util.Locale.ROOT));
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
