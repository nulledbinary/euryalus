package gg.euryalus.command;

import gg.euryalus.scheduler.Schedulers;
import gg.euryalus.text.Text;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * F7 — {@code /fly [player]}: toggles creative-style flight for a player.
 *
 * <p>Gating mirrors the suite convention (see {@code /speed}): {@link #PERMISSION} ({@code euryalus.fly})
 * lets a player toggle their <em>own</em> flight; toggling <em>another</em> player additionally requires
 * {@link #PERMISSION_OTHERS} ({@code euryalus.fly.others}). The base node is the one the F2 rank ladder
 * seeds from {@code trainee} upward.</p>
 *
 * <h2>Folia thread-safety</h2>
 * Flight state is per-player entity state, so on Folia it may only be touched on the <em>target's</em>
 * region thread — never the caller's. Every read-and-flip of {@code allowFlight} is therefore performed
 * inside {@link Schedulers#entity(Player)}; the toggle decision ({@code !current}) is computed there too,
 * so a self-toggle and an other-toggle take the same race-free path. {@code setAllowFlight(false)} is
 * paired with {@code setFlying(false)} so a player who was mid-air doesn't keep gliding on a stale client
 * flag.
 */
public final class FlyCommand {

    /** Toggle your own flight. Seeded from {@code trainee} upward by the F2 ladder. */
    public static final String PERMISSION = "euryalus.fly";
    /** Toggle another player's flight. A strict superset of {@link #PERMISSION}. */
    public static final String PERMISSION_OTHERS = "euryalus.fly.others";

    private FlyCommand() {
    }

    /**
     * Registers {@code /fly} on the given command framework.
     *
     * @param commands the command manager to register against
     */
    public static void register(@NotNull CommandManager commands) {
        commands.register(CommandSpec.create("fly")
                .description("Toggle flight for yourself or another player: /fly [player]")
                .permission(PERMISSION)
                .handler(FlyCommand::handle)
                .completer((sender, args) -> {
                    // Only suggest other players to those who may actually target others.
                    if (args.length <= 1 && sender.hasPermission(PERMISSION_OTHERS)) {
                        return onlinePlayerNames();
                    }
                    return java.util.List.of();
                })
                .build());
    }

    private static void handle(@NotNull CommandContext ctx) {
        Player target = resolveTarget(ctx);
        boolean self = ctx.isPlayer() && ctx.player().getUniqueId().equals(target.getUniqueId());

        // Mutating another player's state requires the elevated node. Re-checked here, on the live
        // sender, regardless of what the tab-completer offered.
        if (!self && !ctx.sender().hasPermission(PERMISSION_OTHERS)) {
            throw new CommandException("<red>You don't have permission to toggle flight for others.");
        }

        // Touch the target on ITS OWN region thread (Folia requirement). Compute the new state inside
        // the task so the read and the write can't straddle a tick/thread boundary.
        Schedulers.entity(target).run(() -> {
            boolean enabled = !target.getAllowFlight();
            target.setAllowFlight(enabled);
            if (!enabled) {
                target.setFlying(false); // don't leave them gliding on a stale flag
            }
            target.sendMessage(Text.mini(enabled
                    ? "<green>Flight <white>enabled<green>."
                    : "<yellow>Flight <white>disabled<yellow>."));
        });

        // Acknowledge to the actor (off the target's thread is fine — this is the sender, not the target).
        if (!self) {
            ctx.reply("<gray>Toggled flight for <white><p><gray>.",
                    Text.placeholder("p", target.getName()));
        }
    }

    /**
     * Resolves the flight target: the named online player if an argument is given, else the sender.
     * Flight only applies to online players, so an unknown/offline name is rejected.
     */
    private static Player resolveTarget(CommandContext ctx) {
        if (ctx.size() > 0) {
            Player online = Bukkit.getPlayerExact(ctx.args()[0]);
            if (online == null) {
                throw new CommandException(Text.mini("<red>Player not online: <white><p>",
                        Text.placeholder("p", ctx.args()[0])));
            }
            return online;
        }
        // No argument: target self. Non-players (console) must name a target.
        if (!ctx.isPlayer()) {
            throw new CommandException("<red>Console must specify a player: <white>/fly <player>");
        }
        return ctx.player();
    }

    private static java.util.List<String> onlinePlayerNames() {
        java.util.List<String> names = new java.util.ArrayList<>();
        for (Player p : Bukkit.getOnlinePlayers()) {
            names.add(p.getName());
        }
        return names;
    }
}
