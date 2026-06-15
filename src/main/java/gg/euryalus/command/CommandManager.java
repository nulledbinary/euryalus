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

        // Auto-provide a `help` literal on any node that has subcommands, so every command in
        // the suite is self-documenting (`/cmd help`) without per-plugin wiring. Skip it if the
        // plugin already defined its own `help` subcommand, so we never shadow custom behaviour.
        if (!spec.children().isEmpty() && !hasChild(spec, "help")) {
            node.then(Commands.literal("help")
                    .executes(ctx -> {
                        renderHelp(spec, ctx.getSource().getSender());
                        return Command.SINGLE_SUCCESS;
                    }));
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

    private static boolean hasChild(CommandSpec spec, String name) {
        for (CommandSpec child : spec.children()) {
            if (child.name().equalsIgnoreCase(name)) {
                return true;
            }
        }
        return false;
    }

    private int run(CommandSpec spec, CommandSender sender, String[] args) {
        if (spec.permission() != null && !sender.hasPermission(spec.permission())) {
            sender.sendMessage(Text.mini("<red>You don't have permission to use this command."));
            return Command.SINGLE_SUCCESS;
        }
        if (spec.handler() == null) {
            renderHelp(spec, sender);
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

    /**
     * Renders a self-documenting help/usage listing for a command: a header with the command's
     * own description, then each subcommand (recursively) with its description. Subcommands the
     * sender lacks permission for are hidden, so the listing matches what they can actually run
     * and never advertises staff-only actions to regular players.
     */
    private void renderHelp(CommandSpec spec, CommandSender sender) {
        String header = spec.description() == null
                ? "<gray>Help for <white>/" + spec.name() + "<gray>:"
                : "<gray>Help for <white>/" + spec.name()
                        + "<gray> <dark_gray>—<gray> " + escape(spec.description()) + ":";
        sender.sendMessage(Text.mini(header));

        if (spec.children().isEmpty()) {
            // A leaf node with no subcommands: the description (already shown) is the usage. If
            // there isn't even a description, fall back to a generic note.
            if (spec.description() == null) {
                sender.sendMessage(Text.mini("<dark_gray>› <gray>Usage: <yellow>/" + spec.name()));
            }
            return;
        }
        renderChildren(spec, "/" + spec.name(), sender);
    }

    private void renderChildren(CommandSpec parent, String path, CommandSender sender) {
        for (CommandSpec child : parent.children()) {
            // Mirror the Brigadier `requires` gate: hide subcommands the sender can't use.
            if (child.permission() != null && !sender.hasPermission(child.permission())) {
                continue;
            }
            String desc = child.description() == null
                    ? ""
                    : "<dark_gray> - <gray>" + escape(child.description());
            sender.sendMessage(Text.mini("<yellow>" + path + " " + child.name() + desc));
            // One level of nesting is shown indented; deeper trees stay terse to avoid spam.
            for (CommandSpec grandchild : child.children()) {
                if (grandchild.permission() != null && !sender.hasPermission(grandchild.permission())) {
                    continue;
                }
                String gdesc = grandchild.description() == null
                        ? ""
                        : "<dark_gray> - <gray>" + escape(grandchild.description());
                sender.sendMessage(Text.mini("  <dark_gray>› <yellow>" + path + " "
                        + child.name() + " " + grandchild.name() + gdesc));
            }
        }
    }

    /**
     * Neutralises MiniMessage tags in author-supplied description text so a literal {@code <}
     * (e.g. in usage hints like {@code addxp <skill>}) renders as text instead of being parsed
     * as markup. Descriptions are developer-authored, not player input, but escaping keeps the
     * generated help robust regardless of what punctuation a description contains.
     */
    private static String escape(String raw) {
        return raw.replace("<", "\\<");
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
