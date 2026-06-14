package gg.euryalus.command;

import org.jetbrains.annotations.NotNull;

/**
 * The body of a command. Throw a {@link CommandException} to abort with a message.
 */
@FunctionalInterface
public interface CommandExecutor {

    /**
     * Runs the command.
     *
     * @param ctx the execution context
     */
    void execute(@NotNull CommandContext ctx);
}
