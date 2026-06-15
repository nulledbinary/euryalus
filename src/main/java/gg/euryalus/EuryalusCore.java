package gg.euryalus;

import gg.euryalus.build.BuildInfo;
import gg.euryalus.command.CommandContext;
import gg.euryalus.command.CommandSpec;
import gg.euryalus.command.FlyCommand;
import gg.euryalus.command.SpeedCommand;
import gg.euryalus.command.VersionCommand;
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
    private BuildInfo buildInfo;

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
        this.buildInfo = new BuildInfo(getClassLoader());
        Bukkit.getPluginManager().registerEvents(new MenuListener(), this);
        registerCoreCommand();
        // F1/F7 core commands. Registered before PluginVisibilityModule so command wiring is in place;
        // the module only intercepts the /version <plugin> probe at preprocess and never the bare card.
        VersionCommand.register(this, commands(), this.buildInfo);
        FlyCommand.register(commands());
        SpeedCommand.register(commands());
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
                .subcommand(CommandSpec.create("commands")
                        .description("List every Euryalus command you can use")
                        .aliases("cmds", "guide")
                        .handler(this::sendCommandGuide)
                        .build())
                .build());
    }

    /**
     * Renders the unified, suite-wide command guide: every top-level command across the Euryalus
     * stack (core, mcMMO, EuryalusPex) grouped by area, each with its usage description.
     *
     * <p>This is the one place a player can discover the whole surface. The per-command {@code help}
     * listings (auto-generated by {@link gg.euryalus.command.CommandManager#renderHelp}) cover a
     * single command tree; the commands themselves live in three separately-loaded plugins with
     * their own {@code CommandManager}s, so the core can't introspect their specs. We therefore
     * emit a curated list in the <em>same</em> MiniMessage line style the framework's help uses
     * ({@code <yellow>/cmd<dark_gray> - <gray>description}), keeping one visual language rather than
     * a parallel help system.</p>
     *
     * <p>Permission-aware to match {@code renderHelp}: every line is gated on the same node that
     * actually guards the command (or shown unconditionally for the open, player-facing ones), so a
     * player only ever sees what they can run and staff-only commands are never advertised. Plugins
     * that aren't installed are skipped via {@link org.bukkit.plugin.PluginManager#isPluginEnabled}
     * so the guide never lists a command that isn't actually present.</p>
     */
    private void sendCommandGuide(CommandContext ctx) {
        var sender = ctx.sender();
        ctx.reply("<gradient:#8a2be2:#00bfff><bold>Euryalus</bold></gradient> <gray>— command guide:");

        // Core (this plugin): always present.
        ctx.reply("<dark_gray>» <gold>Core");
        guideLine(ctx, sender, null, "/euryalus", "Core diagnostics & this guide");
        guideLine(ctx, sender, VersionCommand.PERMISSION, "/version", "Show the Euryalus build information");
        guideLine(ctx, sender, FlyCommand.PERMISSION,
                "/fly [player]", "Toggle flight for yourself or another player");
        guideLine(ctx, sender, SpeedCommand.PERMISSION,
                "/speed <1-10> [player]", "Set flight speed for yourself or another player");

        // mcMMO + practice (EuryalusMcMMO): only if installed.
        if (Bukkit.getPluginManager().isPluginEnabled("EuryalusMcMMO")) {
            ctx.reply("<dark_gray>» <gold>mcMMO & Practice");
            guideLine(ctx, sender, null, "/mcmmo", "View your mcMMO skills");
            guideLine(ctx, sender, "euryalusmcmmo.kit", "/kit <kit>", "Equip a practice kit");
            guideLine(ctx, sender, "euryalusmcmmo.duel", "/duel <player>", "Challenge a player to a 1v1 (or /duel accept)");
            guideLine(ctx, sender, "euryalusmcmmo.admin", "/mcmmo <addxp|setlevel|reload>", "mcMMO administration");
        }

        // Permissions (EuryalusPex): only if installed.
        if (Bukkit.getPluginManager().isPluginEnabled("EuryalusPex")) {
            ctx.reply("<dark_gray>» <gold>Permissions");
            guideLine(ctx, sender, "euryaluspex.grant", "/grant <player> <rank> [duration]", "Grant a (temporary) rank");
            guideLine(ctx, sender, "euryaluspex.admin", "/prefix <player>", "Edit a player's prefix, suffix & permissions");
            guideLine(ctx, sender, "euryaluspex.admin", "/pex", "Permission administration (groups & users)");
        }
    }

    /**
     * Emits one guide line in the framework's help style, but only if {@code permission} is
     * {@code null} (open command) or the sender holds it — mirroring
     * {@link gg.euryalus.command.CommandManager}'s permission-aware help so the guide never lists a
     * command the sender can't actually use. {@code usage} is shown literally; any {@code <...>}
     * tokens are MiniMessage-escaped to render as text rather than markup.
     */
    private void guideLine(CommandContext ctx, org.bukkit.command.CommandSender sender,
                           String permission, String usage, String description) {
        if (permission != null && !sender.hasPermission(permission)) {
            return;
        }
        ctx.reply("<dark_gray>› <yellow>" + usage.replace("<", "\\<")
                + "<dark_gray> - <gray>" + description.replace("<", "\\<"));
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
