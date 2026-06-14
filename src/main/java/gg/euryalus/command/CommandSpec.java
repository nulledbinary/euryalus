package gg.euryalus.command;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * An immutable description of a command: its name, metadata, handler, optional
 * tab-completer and any nested subcommands. Build one with {@link #create(String)} and
 * register it through {@code plugin.commands().register(spec)}.
 *
 * <pre>{@code
 * CommandSpec spec = CommandSpec.create("euryalus")
 *     .description("Euryalus core commands")
 *     .permission("euryalus.admin")
 *     .aliases("eury")
 *     .subcommand(CommandSpec.create("reload")
 *         .handler(ctx -> { reload(); ctx.reply("<green>Reloaded."); })
 *         .build())
 *     .build();
 * }</pre>
 */
public final class CommandSpec {

    /**
     * Starts building a command.
     *
     * @param name the primary command name (no leading slash)
     * @return a new builder
     */
    @NotNull
    public static Builder create(@NotNull String name) {
        return new Builder(name);
    }

    private final String name;
    private final List<String> aliases;
    private final String description;
    private final String permission;
    private final CommandExecutor handler;
    private final TabCompleter completer;
    private final List<CommandSpec> children;

    private CommandSpec(Builder builder) {
        this.name = builder.name;
        this.aliases = List.copyOf(builder.aliases);
        this.description = builder.description;
        this.permission = builder.permission;
        this.handler = builder.handler;
        this.completer = builder.completer;
        this.children = List.copyOf(builder.children);
    }

    /** @return the primary command name */
    @NotNull
    public String name() {
        return this.name;
    }

    /** @return the command aliases */
    @NotNull
    public List<String> aliases() {
        return this.aliases;
    }

    /** @return the help description, or {@code null} */
    @Nullable
    public String description() {
        return this.description;
    }

    /** @return the required permission, or {@code null} if unrestricted */
    @Nullable
    public String permission() {
        return this.permission;
    }

    /** @return the handler, or {@code null} if this node only routes to subcommands */
    @Nullable
    public CommandExecutor handler() {
        return this.handler;
    }

    /** @return the tab-completer, or {@code null} */
    @Nullable
    public TabCompleter completer() {
        return this.completer;
    }

    /** @return the registered subcommands */
    @NotNull
    public List<CommandSpec> children() {
        return this.children;
    }

    /** Fluent builder for {@link CommandSpec}. */
    public static final class Builder {
        private final String name;
        private final List<String> aliases = new ArrayList<>();
        private String description;
        private String permission;
        private CommandExecutor handler;
        private TabCompleter completer;
        private final List<CommandSpec> children = new ArrayList<>();

        private Builder(String name) {
            this.name = name;
        }

        /**
         * @param aliases alternate names for the command
         * @return this builder
         */
        @NotNull
        public Builder aliases(@NotNull String... aliases) {
            this.aliases.addAll(List.of(aliases));
            return this;
        }

        /**
         * @param description a short help description
         * @return this builder
         */
        @NotNull
        public Builder description(@NotNull String description) {
            this.description = description;
            return this;
        }

        /**
         * @param permission the permission node required to use (and see) the command
         * @return this builder
         */
        @NotNull
        public Builder permission(@NotNull String permission) {
            this.permission = permission;
            return this;
        }

        /**
         * @param handler the command body
         * @return this builder
         */
        @NotNull
        public Builder handler(@NotNull CommandExecutor handler) {
            this.handler = handler;
            return this;
        }

        /**
         * @param completer suggestions for free-form arguments
         * @return this builder
         */
        @NotNull
        public Builder completer(@NotNull TabCompleter completer) {
            this.completer = completer;
            return this;
        }

        /**
         * Adds a subcommand. Subcommands are matched before free-form arguments.
         *
         * @param child the subcommand
         * @return this builder
         */
        @NotNull
        public Builder subcommand(@NotNull CommandSpec child) {
            this.children.add(child);
            return this;
        }

        /**
         * @return the built, immutable spec
         */
        @NotNull
        public CommandSpec build() {
            return new CommandSpec(this);
        }
    }
}
