package gg.euryalus.command;

import gg.euryalus.text.Text;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

/**
 * Thrown by a command handler to abort execution and send a message back to the
 * sender. The framework catches it, so handlers can fail fast on bad input:
 *
 * <pre>{@code
 * Player target = Bukkit.getPlayerExact(ctx.arg(0, ""));
 * if (target == null) throw new CommandException("<red>Player not found.");
 * }</pre>
 */
public final class CommandException extends RuntimeException {

    private final transient Component message;

    /**
     * @param miniMessage a MiniMessage string shown to the sender
     */
    public CommandException(@NotNull String miniMessage) {
        this(Text.mini(miniMessage));
    }

    /**
     * @param message the component shown to the sender
     */
    public CommandException(@NotNull Component message) {
        super(Text.plain(message));
        this.message = message;
    }

    /**
     * @return the message to display to the sender
     */
    @NotNull
    public Component componentMessage() {
        return this.message;
    }
}
