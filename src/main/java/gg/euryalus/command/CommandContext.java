package gg.euryalus.command;

import gg.euryalus.text.Text;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;
import java.util.OptionalInt;

/**
 * The execution context handed to a command {@link CommandExecutor handler}: who ran
 * the command, the label used, and the raw arguments, plus typed accessors and reply
 * helpers.
 */
public final class CommandContext {

    private final CommandSender sender;
    private final String label;
    private final String[] args;

    CommandContext(@NotNull CommandSender sender, @NotNull String label, @NotNull String[] args) {
        this.sender = sender;
        this.label = label;
        this.args = args;
    }

    /** @return the sender that executed the command */
    @NotNull
    public CommandSender sender() {
        return this.sender;
    }

    /** @return the label/alias the command was invoked with */
    @NotNull
    public String label() {
        return this.label;
    }

    /** @return {@code true} if the sender is a player */
    public boolean isPlayer() {
        return this.sender instanceof Player;
    }

    /**
     * @return the sender as a player
     * @throws CommandException if the sender is not a player
     */
    @NotNull
    public Player player() {
        if (this.sender instanceof Player player) {
            return player;
        }
        throw new CommandException("<red>This command can only be used by players.");
    }

    /** @return the raw argument array */
    @NotNull
    public String[] args() {
        return this.args;
    }

    /** @return the number of arguments supplied */
    public int size() {
        return this.args.length;
    }

    /**
     * @param index the argument index
     * @return the argument at {@code index}, if present
     */
    @NotNull
    public Optional<String> arg(int index) {
        return index >= 0 && index < this.args.length ? Optional.of(this.args[index]) : Optional.empty();
    }

    /**
     * @param index the argument index
     * @param def   the fallback if the argument is absent
     * @return the argument at {@code index}, or {@code def}
     */
    @NotNull
    public String arg(int index, @NotNull String def) {
        return arg(index).orElse(def);
    }

    /**
     * @param index the argument index
     * @return the argument parsed as an int, if present and numeric
     */
    @NotNull
    public OptionalInt intArg(int index) {
        Optional<String> raw = arg(index);
        if (raw.isPresent()) {
            try {
                return OptionalInt.of(Integer.parseInt(raw.get()));
            } catch (NumberFormatException ignored) {
                // fall through
            }
        }
        return OptionalInt.empty();
    }

    /**
     * Joins all arguments from {@code from} (inclusive) with spaces.
     *
     * @param from the starting index
     * @return the joined remainder, or an empty string
     */
    @NotNull
    public String joinArgs(int from) {
        if (from >= this.args.length) {
            return "";
        }
        return String.join(" ", java.util.Arrays.copyOfRange(this.args, from, this.args.length));
    }

    /**
     * Sends a MiniMessage reply to the sender.
     *
     * @param miniMessage the markup
     * @param resolvers   optional tag resolvers
     */
    public void reply(@NotNull String miniMessage, @NotNull TagResolver... resolvers) {
        this.sender.sendMessage(Text.mini(miniMessage, resolvers));
    }

    /**
     * Sends a component reply to the sender.
     *
     * @param component the component
     */
    public void reply(@NotNull Component component) {
        this.sender.sendMessage(component);
    }
}
