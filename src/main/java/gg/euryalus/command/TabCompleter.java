package gg.euryalus.command;

import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Supplies tab-completion suggestions for a command's free-form arguments.
 */
@FunctionalInterface
public interface TabCompleter {

    /**
     * @param sender the sender requesting completion
     * @param args   the arguments typed so far (the last element is the partial token)
     * @return candidate completions; the framework filters them by the partial token
     */
    @NotNull
    List<String> complete(@NotNull CommandSender sender, @NotNull String[] args);
}
