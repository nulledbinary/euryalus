package gg.euryalus.command;

import gg.euryalus.scheduler.Schedulers;
import gg.euryalus.text.Text;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * F7 — {@code /speed <1-10> [player]}: sets a player's <em>flight</em> speed. Walk speed is never
 * touched.
 *
 * <p>Gating mirrors {@code /fly}: {@link #PERMISSION} ({@code euryalus.speed}) sets your own flight
 * speed; setting <em>another</em> player's additionally requires {@link #PERMISSION_OTHERS}
 * ({@code euryalus.speed.others}). The base node is seeded from {@code trainee} upward by the F2 ladder.</p>
 *
 * <h2>Input is untrusted — clamp server-side</h2>
 * The level is a client-supplied value, so it is validated entirely server-side:
 * <ul>
 *   <li>It must parse as an integer; anything else is rejected with usage.</li>
 *   <li>It must be within {@link #MIN_LEVEL}..{@link #MAX_LEVEL}; out-of-range is <em>rejected</em> with a
 *       clear message rather than silently coerced, so a typo is visible.</li>
 *   <li>As defence in depth, the mapped float is additionally hard-clamped to the legal Bukkit fly-speed
 *       band before it is ever handed to {@link Player#setFlySpeed(float)} — an unvalidated or NaN value
 *       must never reach the client.</li>
 * </ul>
 * Levels map linearly onto Bukkit's fly-speed range: level {@code n} &rarr; {@code n / 10f}, so level 1
 * is the vanilla default ({@code 0.1}) and level 10 is the maximum ({@code 1.0}).
 *
 * <h2>Folia thread-safety</h2>
 * Fly speed is per-player entity state, so the write happens on the <em>target's</em> region thread via
 * {@link Schedulers#entity(Player)}, never the caller's.
 */
public final class SpeedCommand {

    /** Set your own flight speed. Seeded from {@code trainee} upward by the F2 ladder. */
    public static final String PERMISSION = "euryalus.speed";
    /** Set another player's flight speed. A strict superset of {@link #PERMISSION}. */
    public static final String PERMISSION_OTHERS = "euryalus.speed.others";

    /** Inclusive lower bound of the user-facing speed scale. */
    public static final int MIN_LEVEL = 1;
    /** Inclusive upper bound of the user-facing speed scale. */
    public static final int MAX_LEVEL = 10;

    /** Bukkit's hard limit for {@link Player#setFlySpeed(float)} magnitude; we only ever go positive. */
    private static final float MAX_FLY_SPEED = 1.0f;
    /** Smallest fly speed we will set (level 1 = vanilla default). Keeps the player able to move. */
    private static final float MIN_FLY_SPEED = 0.1f;

    private SpeedCommand() {
    }

    /**
     * Registers {@code /speed} on the given command framework.
     *
     * @param commands the command manager to register against
     */
    public static void register(@NotNull CommandManager commands) {
        commands.register(CommandSpec.create("speed")
                .description("Set flight speed for yourself or another player: /speed <1-10> [player]")
                .permission(PERMISSION)
                .handler(SpeedCommand::handle)
                .completer(SpeedCommand::complete)
                .build());
    }

    private static void handle(@NotNull CommandContext ctx) {
        if (ctx.size() < 1) {
            throw new CommandException("<red>Usage: <white>/speed <1-10> [player]");
        }

        // --- validate the level entirely server-side -------------------------------------------
        int level;
        try {
            level = Integer.parseInt(ctx.args()[0].trim());
        } catch (NumberFormatException e) {
            throw new CommandException(Text.mini(
                    "<red>Speed must be a whole number between <white><min><red> and <white><max><red>.",
                    Text.placeholder("min", MIN_LEVEL), Text.placeholder("max", MAX_LEVEL)));
        }
        if (level < MIN_LEVEL || level > MAX_LEVEL) {
            throw new CommandException(Text.mini(
                    "<red>Speed <white><lvl><red> is out of range — choose <white><min><red>-<white><max><red>.",
                    Text.placeholder("lvl", level),
                    Text.placeholder("min", MIN_LEVEL), Text.placeholder("max", MAX_LEVEL)));
        }

        Player target = resolveTarget(ctx);
        boolean self = ctx.isPlayer() && ctx.player().getUniqueId().equals(target.getUniqueId());
        if (!self && !ctx.sender().hasPermission(PERMISSION_OTHERS)) {
            throw new CommandException("<red>You don't have permission to set flight speed for others.");
        }

        // Map, then HARD-CLAMP as defence in depth: even though level is already bounded, never hand
        // an out-of-band (or NaN) float to setFlySpeed — that is the value that reaches the client.
        float flySpeed = clamp((float) level / MAX_LEVEL, MIN_FLY_SPEED, MAX_FLY_SPEED);

        Schedulers.entity(target).run(() -> {
            target.setFlySpeed(flySpeed); // FLIGHT speed only — walk speed is deliberately untouched.
            target.sendMessage(Text.mini("<green>Flight speed set to <white><lvl><green>.",
                    Text.placeholder("lvl", level)));
        });

        if (!self) {
            ctx.reply("<gray>Set <white><p><gray>'s flight speed to <white><lvl><gray>.",
                    Text.placeholder("p", target.getName()), Text.placeholder("lvl", level));
        }
    }

    private static Player resolveTarget(CommandContext ctx) {
        if (ctx.size() > 1) {
            Player online = Bukkit.getPlayerExact(ctx.args()[1]);
            if (online == null) {
                throw new CommandException(Text.mini("<red>Player not online: <white><p>",
                        Text.placeholder("p", ctx.args()[1])));
            }
            return online;
        }
        if (!ctx.isPlayer()) {
            throw new CommandException("<red>Console must specify a player: <white>/speed <1-10> <player>");
        }
        return ctx.player();
    }

    private static java.util.List<String> complete(org.bukkit.command.CommandSender sender, String[] args) {
        if (args.length == 1) {
            // Offer the valid speed levels.
            java.util.List<String> levels = new java.util.ArrayList<>(MAX_LEVEL);
            for (int i = MIN_LEVEL; i <= MAX_LEVEL; i++) {
                levels.add(Integer.toString(i));
            }
            return levels;
        }
        if (args.length == 2 && sender.hasPermission(PERMISSION_OTHERS)) {
            java.util.List<String> names = new java.util.ArrayList<>();
            for (Player p : Bukkit.getOnlinePlayers()) {
                names.add(p.getName());
            }
            return names;
        }
        return java.util.List.of();
    }

    private static float clamp(float value, float min, float max) {
        if (Float.isNaN(value)) {
            return min;
        }
        return Math.max(min, Math.min(max, value));
    }
}
