package gg.euryalus.module;

import gg.euryalus.config.ConfigFile;
import gg.euryalus.event.Events;
import gg.euryalus.plugin.AbstractModule;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.server.ServerCommandEvent;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Hides the Euryalus stack from server-fingerprinting commands.
 *
 * <p>When a player without the bypass permission runs {@code /plugins} (or {@code /pl}, and the
 * namespaced {@code bukkit:} variants), the listing is intercepted and reprinted with the
 * configured plugins removed. The same players running {@code /version <plugin>} (or
 * {@code /ver}, {@code /about}, {@code /icanhasbukkit}) against a hidden plugin get the vanilla
 * "no such plugin" response, so a hidden plugin can't be confirmed by probing its version.</p>
 *
 * <p>Ops and the console hold {@code euryalus.plugins.viewall} by default and always see the
 * true, unfiltered output. Everything is driven by the {@code plugin-visibility} section of the
 * core {@code config.yml}; settings are read once on enable.</p>
 */
public final class PluginVisibilityModule extends AbstractModule {

    /** Commands that print the full plugin list. */
    private static final Set<String> LIST_COMMANDS = Set.of("plugins", "pl");
    /** Commands that can reveal a single plugin's presence/version. */
    private static final Set<String> VERSION_COMMANDS = Set.of("version", "ver", "about", "icanhasbukkit");

    private String bypassPermission;
    private Set<String> hiddenExact;     // lower-cased exact names
    private List<String> hiddenPrefixes; // lower-cased prefixes

    @NotNull
    @Override
    public String name() {
        return "PluginVisibility";
    }

    @Override
    public void onEnable() {
        ConfigFile config = plugin().config("config.yml");

        if (!config.getBoolean("plugin-visibility.enabled", true)) {
            logger().info("Plugin visibility filtering is disabled by config.");
            return;
        }

        this.bypassPermission = config.getString(
                "plugin-visibility.bypass-permission", "euryalus.plugins.viewall");
        this.hiddenExact = lowerCasedSet(config.raw().getStringList("plugin-visibility.hidden"));
        this.hiddenPrefixes = lowerCasedSet(config.raw().getStringList("plugin-visibility.hidden-prefixes"))
                .stream().toList();

        // Players: cancel the listing/probe before it executes and answer ourselves.
        Events.subscribe(PlayerCommandPreprocessEvent.class)
                .ignoreCancelled()
                .handler(e -> {
                    if (intercept(e.getPlayer(), e.getMessage())) {
                        e.setCancelled(true);
                    }
                })
                .bindWith(this);

        // Console / command blocks (getCommand() carries no leading slash).
        Events.subscribe(ServerCommandEvent.class)
                .ignoreCancelled()
                .handler(e -> {
                    if (intercept(e.getSender(), e.getCommand())) {
                        e.setCancelled(true);
                    }
                })
                .bindWith(this);

        logger().info("Plugin visibility filtering active — hiding {} name(s) and {} prefix(es).",
                this.hiddenExact.size(), this.hiddenPrefixes.size());
    }

    /**
     * @return {@code true} if the command was a plugin-revealing one that we answered ourselves
     *         (the caller should cancel the event); {@code false} to let it run normally
     */
    private boolean intercept(CommandSender sender, String rawLine) {
        String line = (rawLine.startsWith("/") ? rawLine.substring(1) : rawLine).trim();
        if (line.isEmpty()) {
            return false;
        }
        String[] parts = line.split("\\s+");
        String root = stripNamespace(parts[0].toLowerCase(Locale.ROOT));

        if (LIST_COMMANDS.contains(root)) {
            if (sender.hasPermission(this.bypassPermission)) {
                return false; // staff see the real list
            }
            sendFilteredList(sender);
            return true;
        }

        if (VERSION_COMMANDS.contains(root)) {
            if (parts.length < 2 || sender.hasPermission(this.bypassPermission)) {
                return false; // bare /version is the harmless server version; staff bypass
            }
            if (isHidden(parts[1])) {
                // Mirror Bukkit's own wording so a hidden plugin is indistinguishable from absent.
                sender.sendMessage(Component.text(
                        "This server is not running any plugin by that name.", NamedTextColor.RED));
                sender.sendMessage(Component.text(
                        "Use /plugins to get a list of plugins.", NamedTextColor.RED));
                return true;
            }
        }
        return false;
    }

    private void sendFilteredList(CommandSender sender) {
        List<Plugin> visible = Arrays.stream(Bukkit.getPluginManager().getPlugins())
                .filter(p -> !isHidden(p.getName()))
                .sorted(Comparator.comparing(p -> p.getName().toLowerCase(Locale.ROOT)))
                .toList();

        sender.sendMessage(Component.text()
                .append(Component.text("Server Plugins ", NamedTextColor.GRAY))
                .append(Component.text("(" + visible.size() + "):", NamedTextColor.DARK_GRAY))
                .build());

        TextComponent.Builder line = Component.text();
        for (int i = 0; i < visible.size(); i++) {
            Plugin p = visible.get(i);
            if (i > 0) {
                line.append(Component.text(", ", NamedTextColor.GRAY));
            }
            line.append(Component.text(p.getName(),
                    p.isEnabled() ? NamedTextColor.GREEN : NamedTextColor.RED));
        }
        sender.sendMessage(line.build());
    }

    private boolean isHidden(String pluginName) {
        String lower = pluginName.toLowerCase(Locale.ROOT);
        if (this.hiddenExact.contains(lower)) {
            return true;
        }
        for (String prefix : this.hiddenPrefixes) {
            if (!prefix.isEmpty() && lower.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    /** Strips a {@code namespace:} prefix (e.g. {@code bukkit:plugins} &rarr; {@code plugins}). */
    private static String stripNamespace(String label) {
        int idx = label.indexOf(':');
        return idx >= 0 ? label.substring(idx + 1) : label;
    }

    private static Set<String> lowerCasedSet(List<String> values) {
        return values.stream().map(s -> s.toLowerCase(Locale.ROOT)).collect(java.util.stream.Collectors.toUnmodifiableSet());
    }
}
