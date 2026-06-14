package gg.euryalus.terminable;

/**
 * An {@link AutoCloseable} that represents a disposable resource &mdash; an event
 * subscription, a scheduled task, a database connection, and so on.
 *
 * <p>Terminables are the backbone of Euryalus' lifecycle management. Anything that
 * needs to be cleaned up when a {@link gg.euryalus.plugin.Module module} or plugin
 * shuts down can be {@link #bindWith(TerminableConsumer) bound} to a
 * {@link TerminableConsumer}, removing the need for manual book-keeping.</p>
 */
@FunctionalInterface
public interface Terminable extends AutoCloseable {

    /** A terminable that does nothing when closed. */
    Terminable EMPTY = () -> {};

    /**
     * Releases this resource.
     *
     * @throws Exception if termination fails
     */
    @Override
    void close() throws Exception;

    /**
     * @return {@code true} if this terminable has already been closed
     */
    default boolean isClosed() {
        return false;
    }

    /**
     * Closes this terminable, swallowing (but logging) any exception thrown.
     *
     * @return the exception thrown during termination, if any
     */
    default Exception closeSilently() {
        try {
            close();
            return null;
        } catch (Exception e) {
            return e;
        }
    }

    /**
     * Binds this terminable with the given consumer so it is closed automatically
     * when the consumer terminates.
     *
     * @param consumer the consumer to bind with
     */
    default void bindWith(TerminableConsumer consumer) {
        consumer.bind(this);
    }
}
