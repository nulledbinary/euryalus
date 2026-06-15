package gg.euryalus.command;

import gg.euryalus.build.BuildInfo;
import gg.euryalus.text.Text;
import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

/**
 * F1 — {@code /version}: prints the Euryalus build card (plugin name, version, build id) and, on a
 * development ({@code -SNAPSHOT}) build, a dev tag carrying the build timestamp. Final builds show
 * name/version/build only.
 *
 * <h2>Reconciliation with {@link gg.euryalus.module.PluginVisibilityModule}</h2>
 * The anti-leak module intercepts {@code /version <plugin>} at {@code PlayerCommandPreprocessEvent}
 * and answers a "no such plugin" for hidden plugins — but it deliberately lets the <em>bare</em>
 * {@code /version} (no arguments) through, and lets {@code /version <visible-plugin>} fall to the
 * server. This command is built to dovetail with that contract:
 * <ul>
 *   <li><b>Bare {@code /version}</b> (no args) &rarr; the Euryalus build card. This is the only form
 *       this command "owns"; it is exactly the form the visibility module passes through, so the
 *       card is never swallowed.</li>
 *   <li><b>{@code /version <args>}</b> &rarr; delegated verbatim to the server's own
 *       {@code minecraft:version} so the vanilla "running X version Y" lookup still works. By the
 *       time control reaches here the preprocess module has already filtered out any hidden-plugin
 *       probe, so delegating cannot leak a hidden plugin. {@code dispatchCommand} does not refire the
 *       preprocess event, so there is no interception loop.</li>
 * </ul>
 * The command's primary name is {@code euryalusversion} (with {@code version}/{@code ver}/{@code euver}
 * aliases) so it reads unambiguously in {@code /help} and never relies on shadowing the server's own
 * {@code version} literal to function.
 */
public final class VersionCommand {

    /** The node gating the command. Mirrors the core's {@code euryalus.command} family (F2 ladder). */
    public static final String PERMISSION = "euryalus.command.version";

    /**
     * The server's built-in version command, addressed by its Bukkit fallback namespace so delegation
     * targets the real command and never re-enters this one. On Paper/Spigot the {@code /version}
     * (and {@code /ver}, {@code /about}, {@code /icanhasbukkit}) command is a <em>Bukkit</em> command,
     * registered under the {@code bukkit:} prefix — not {@code minecraft:} (which is the vanilla
     * datapack namespace).
     */
    private static final String VANILLA_VERSION = "bukkit:version";

    private VersionCommand() {
    }

    /**
     * Registers {@code /version} (and aliases) on the given plugin's command framework.
     *
     * @param plugin   the owning plugin (for name/logging)
     * @param commands the command manager to register against
     * @param build    the loaded build metadata
     */
    public static void register(@NotNull Plugin plugin, @NotNull CommandManager commands,
                                @NotNull BuildInfo build) {
        commands.register(CommandSpec.create("euryalusversion")
                .description("Show the Euryalus build information")
                .aliases("version", "ver", "euver")
                .permission(PERMISSION)
                .handler(ctx -> handle(plugin, build, ctx))
                .completer((sender, args) -> java.util.List.of())
                .build());
    }

    private static void handle(Plugin plugin, BuildInfo build, CommandContext ctx) {
        // Any argument form is a server/plugin version query, not our build card — hand it back to the
        // vanilla command. The anti-leak module has already filtered hidden-plugin probes upstream.
        if (ctx.size() > 0) {
            Bukkit.dispatchCommand(ctx.sender(), VANILLA_VERSION + " " + ctx.joinArgs(0));
            return;
        }

        String name = plugin.getName();
        ctx.reply("<gradient:#8a2be2:#00bfff><bold><name></bold></gradient> <gray>v<white><version>",
                Text.placeholder("name", name),
                Text.placeholder("version", build.version()));
        ctx.reply("<dark_gray>› <gray>Build: <white><build>",
                Text.placeholder("build", build.buildId()));

        // DEV builds (a -SNAPSHOT version) additionally carry the full build timestamp as a dev tag;
        // FINAL builds intentionally show name/version/build only.
        if (build.channel() == BuildInfo.Channel.DEV) {
            ctx.reply("<dark_gray>› <gray>Channel: <aqua>DEV <dark_gray>(<gray>built <white><ts><dark_gray>)",
                    Text.placeholder("ts", build.buildTimestamp()));
        } else {
            ctx.reply("<dark_gray>› <gray>Channel: <green>FINAL");
        }
    }
}
