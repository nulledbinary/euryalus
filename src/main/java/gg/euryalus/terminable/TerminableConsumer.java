package gg.euryalus.terminable;

import org.jetbrains.annotations.NotNull;

/**
 * Something that can accept {@link AutoCloseable}s and take responsibility for
 * closing them later &mdash; typically a {@link gg.euryalus.plugin.Module} or plugin
 * whose lifecycle the bound resources should follow.
 */
public interface TerminableConsumer {

    /**
     * Binds the given closeable with this consumer.
     *
     * @param terminable the resource to bind
     * @param <T>        the closeable type
     * @return the same instance, for chaining
     */
    @NotNull
    <T extends AutoCloseable> T bind(@NotNull T terminable);
}
