package gg.euryalus.scheduler;

import org.jetbrains.annotations.NotNull;

import java.time.Duration;
import java.util.function.Consumer;

/**
 * Entry point for scheduling work, wrapping the Bukkit scheduler in a fluent,
 * handle-returning API.
 *
 * <pre>{@code
 * Schedulers.sync().run(() -> ...);                       // next tick, main thread
 * Schedulers.async().after(Duration.ofSeconds(5)).run(); // later, off-thread
 * Schedulers.sync().every(20).run(task -> {              // every second, self-cancelling
 *     if (done) task.cancel();
 * });
 * }</pre>
 */
public final class Schedulers {

    private Schedulers() {
    }

    /**
     * @return a builder for tasks that run on the server's main thread
     */
    @NotNull
    public static TaskBuilder sync() {
        return new TaskBuilder(false);
    }

    /**
     * @return a builder for tasks that run off the main thread
     */
    @NotNull
    public static TaskBuilder async() {
        return new TaskBuilder(true);
    }

    /**
     * Runs an action on the main thread next tick.
     *
     * @param action the work to run
     * @return the task handle
     */
    @NotNull
    public static Task runSync(@NotNull Runnable action) {
        return sync().run(action);
    }

    /**
     * Runs an action off the main thread as soon as possible.
     *
     * @param action the work to run
     * @return the task handle
     */
    @NotNull
    public static Task runAsync(@NotNull Runnable action) {
        return async().run(action);
    }

    /**
     * Runs an action on the main thread after a delay.
     *
     * @param delay  the delay
     * @param action the work to run
     * @return the task handle
     */
    @NotNull
    public static Task laterSync(@NotNull Duration delay, @NotNull Runnable action) {
        return sync().after(delay).run(action);
    }

    /**
     * Runs a repeating action on the main thread.
     *
     * @param period the period between executions
     * @param action the work to run, receiving its own handle
     * @return the task handle
     */
    @NotNull
    public static Task repeatSync(@NotNull Duration period, @NotNull Consumer<Task> action) {
        return sync().every(period).run(action);
    }
}
