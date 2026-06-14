package gg.euryalus.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import gg.euryalus.text.Text;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;

/**
 * Bridges {@link CommandSpec}s onto Paper's Brigadier command system.
 *
 * <p>Specs are collected as plugins register them and committed to the server during
 * the {@code COMMANDS} lifecycle event. Register your commands during plugin/module
 * enable; that is the window the bridge reads from.</p>
 */
public final class CommandManager {

    private final Plugin plugin;
    private final List<CommandSpec> commands = new ArrayList<>();
    private boolean bridged;

    public CommandManager(@NotNull Plugin plugin) {
        this.plugin = plugin;
    }

    /**
     * Queues a command for registration.
     *
     * @param spec the command to register
     * @return the same spec
     */
    @NotNull
    public CommandSpec register(@NotNull CommandSpec spec) {
        this.commands.add(spec);
        return spec;
    }

    /**
     * Attaches the Brigadier lifecycle handler. Call once, during plugin enable, after
     * commands have been queued.
     */
    public void bridge() {
        if (this.bridged) {
            return;
        }
        this.bridged = true;
        this.plugin.getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {
            Commands registrar = event.registrar();
            for (CommandSpec spec : this.commands) {
                registrar.register(buildNode(spec).build(), spec.description(), spec.aliases());
            }
        });
    }

    private LiteralArgumentBuilder<CommandSourceStack> buildNode(CommandSpec spec) {
        LiteralArgumentBuilder<CommandSourceStack> node = Commands.literal(spec.name());
        if (spec.permission() != null) {
            node.requires(src -> src.getSender().hasPermission(spec.permission()));
        }
        // Bare invocation (no further input) routes to the handler with no args.
        node.executes(ctx -> run(spec, ctx.getSource().getSender(), new String[0]));

        for (CommandSpec child : spec.children()) {
            node.then(buildNode(child));
        }

        // A greedy string captures any free-form arguments not matched by a subcommand.
        if (spec.handler() != null) {
            RequiredArgumentBuilder<CommandSourceStack, String> args =
                    Commands.argument("args", StringArgumentType.greedyString());
            args.executes(ctx -> run(spec, ctx.getSource().getSender(),
                    tokenize(StringArgumentType.getString(ctx, "args"))));
            if (spec.completer() != null) {
                args.suggests((ctx, builder) -> suggest(spec, ctx.getSource().getSender(), builder));
            }
            node.then(args);
        }
        return node;
    }

    private int run(CommandSpec spec, CommandSender sender, String[] args) {
        if (spec.permission() != null && !sender.hasPermission(spec.permission())) {
            sender.sendMessage(Text.mini("<red>You don't have permission to use this command."));
            return Command.SINGLE_SUCCESS;
        }
        if (spec.handler() == null) {
            sendUsage(spec, sender);
            return Command.SINGLE_SUCCESS;
        }
        try {
            spec.handler().execute(new CommandContext(sender, spec.name(), args));
        } catch (CommandException e) {
            sender.sendMessage(e.componentMessage());
        } catch (Throwable t) {
            sender.sendMessage(Text.mini("<red>An internal error occurred while running this command."));
            this.plugin.getSLF4JLogger().error("Error executing /{}", spec.name(), t);
        }
        return Command.SINGLE_SUCCESS;
    }

    private void sendUsage(CommandSpec spec, CommandSender sender) {
        if (spec.children().isEmpty()) {
            sender.sendMessage(Text.mini("<red>Invalid usage."));
            return;
        }
        sender.sendMessage(Text.mini("<gray>Subcommands of <white>/" + spec.name() + "<gray>:"));
        for (CommandSpec child : spec.children()) {
            String desc = child.description() == null ? "" : "<dark_gray> - <gray>" + child.description();
            sender.sendMessage(Text.mini("<yellow>/" + spec.name() + " " + child.name() + desc));
        }
    }

    private CompletableFuture<Suggestions> suggest(CommandSpec spec, CommandSender sender, SuggestionsBuilder builder) {
        String remaining = builder.getRemaining();
        List<String> tokens = new ArrayList<>();
        if (remaining.isEmpty()) {
            tokens.add("");
        } else {
            for (String part : remaining.split("\\s+", -1)) {
                tokens.add(part);
            }
        }
        String last = tokens.get(tokens.size() - 1);

        List<String> options;
        try {
            options = spec.completer().complete(sender, tokens.toArray(new String[0]));
        } catch (Throwable t) {
            options = List.of();
        }

        SuggestionsBuilder offset = builder.createOffset(builder.getStart() + remaining.length() - last.length());
        String lower = last.toLowerCase(Locale.ROOT);
        for (String option : options) {
            if (option != null && option.toLowerCase(Locale.ROOT).startsWith(lower)) {
                offset.suggest(option);
            }
        }
        return offset.buildFuture();
    }

    private static String[] tokenize(String raw) {
        String trimmed = raw.strip();
        return trimmed.isEmpty() ? new String[0] : trimmed.split("\\s+");
    }
}
