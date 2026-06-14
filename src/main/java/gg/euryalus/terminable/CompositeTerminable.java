package gg.euryalus.terminable;

import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * A {@link TerminableConsumer} that holds a collection of bound resources and closes
 * them all &mdash; in reverse order of registration &mdash; when it is itself closed.
 *
 * <p>This is what backs the lifecycle of every {@link gg.euryalus.plugin.Module} and
 * {@link gg.euryalus.plugin.EuryalusPlugin}. Bind your subscriptions and tasks to it
 * and forget about them; they go away when the owner does.</p>
 */
public final class CompositeTerminable implements Terminable, TerminableConsumer {

    /**
     * @return a new, empty composite terminable
     */
    @NotNull
    public static CompositeTerminable create() {
        return new CompositeTerminable();
    }

    private final Deque<AutoCloseable> closeables = new ConcurrentLinkedDeque<>();
    private final AtomicBoolean closed = new AtomicBoolean(false);

    private CompositeTerminable() {
    }

    @NotNull
    @Override
    public <T extends AutoCloseable> T bind(@NotNull T terminable) {
        if (terminable == null) {
            throw new NullPointerException("terminable");
        }
        this.closeables.push(terminable);
        return terminable;
    }

    @Override
    public void close() throws CompositeClosingException {
        if (!this.closed.compareAndSet(false, true)) {
            return;
        }

        List<Exception> caught = new ArrayList<>();
        AutoCloseable ac;
        while ((ac = this.closeables.poll()) != null) {
            try {
                ac.close();
            } catch (Exception e) {
                caught.add(e);
            }
        }

        if (!caught.isEmpty()) {
            throw new CompositeClosingException(caught);
        }
    }

    @Override
    public boolean isClosed() {
        return this.closed.get();
    }

    /** An exception aggregating every failure encountered while closing children. */
    public static final class CompositeClosingException extends Exception {
        private final transient List<Exception> causes;

        CompositeClosingException(List<Exception> causes) {
            super(causes.size() + " exception(s) thrown while closing terminables");
            this.causes = causes;
        }

        /** @return the individual exceptions that were thrown */
        @NotNull
        public List<Exception> causes() {
            return this.causes;
        }

        /** Prints the stack trace of every aggregated cause. */
        public void printAllStackTraces() {
            for (Exception cause : this.causes) {
                cause.printStackTrace();
            }
        }
    }
}
