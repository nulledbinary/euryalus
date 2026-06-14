package gg.euryalus.scheduler;

import gg.euryalus.terminable.Terminable;

/**
 * A handle to a scheduled task. Closing (or {@linkplain #cancel() cancelling}) it stops
 * future executions; binding it to a module cancels it automatically on shutdown.
 */
public interface Task extends Terminable {

    /** Cancels the task. Equivalent to {@link #closeSilently()}. */
    default void cancel() {
        closeSilently();
    }

    /** @return how many times the task body has started executing */
    long executions();
}
