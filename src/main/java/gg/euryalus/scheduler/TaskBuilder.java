package gg.euryalus.scheduler;

import gg.euryalus.Euryalus;
import org.bukkit.Bukkit;
import org.bukkit.scheduler.BukkitScheduler;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.NotNull;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

/**
 * Fluent builder for a scheduled {@link Task}. Obtain one from {@link Schedulers}.
 *
 * <p>Durations are expressed either in server ticks (20 per second) or {@link Duration}s,
 * whichever reads better at the call site.</p>
 */
public final class TaskBuilder {

    private static final long MILLIS_PER_TICK = 50L;

    private final boolean async;
    private long delayTicks = 0L;
    private long periodTicks = -1L;

    TaskBuilder(boolean async) {
        this.async = async;
    }

    /**
     * Delays the first execution.
     *
     * @param ticks the delay, in ticks
     * @return this builder
     */
    @NotNull
    public TaskBuilder after(long ticks) {
        this.delayTicks = Math.max(0L, ticks);
        return this;
    }

    /**
     * Delays the first execution.
     *
     * @param duration the delay
     * @return this builder
     */
    @NotNull
    public TaskBuilder after(@NotNull Duration duration) {
        return after(toTicks(duration));
    }

    /**
     * Repeats execution on a fixed period.
     *
     * @param ticks the period between executions, in ticks
     * @return this builder
     */
    @NotNull
    public TaskBuilder every(long ticks) {
        this.periodTicks = Math.max(1L, ticks);
        return this;
    }

    /**
     * Repeats execution on a fixed period.
     *
     * @param duration the period between executions
     * @return this builder
     */
    @NotNull
    public TaskBuilder every(@NotNull Duration duration) {
        return every(toTicks(duration));
    }

    /**
     * Schedules the given action.
     *
     * @param action the work to run
     * @return a handle to the scheduled task
     */
    @NotNull
    public Task run(@NotNull Runnable action) {
        return run(task -> action.run());
    }

    /**
     * Schedules an action that receives its own {@link Task} handle, so it can cancel
     * itself.
     *
     * @param action the work to run
     * @return a handle to the scheduled task
     */
    @NotNull
    public Task run(@NotNull Consumer<Task> action) {
        TaskImpl task = new TaskImpl(action);
        BukkitScheduler scheduler = Bukkit.getScheduler();
        var plugin = Euryalus.plugin();

        BukkitTask handle;
        if (this.periodTicks >= 0) {
            handle = this.async
                    ? scheduler.runTaskTimerAsynchronously(plugin, task, this.delayTicks, this.periodTicks)
                    : scheduler.runTaskTimer(plugin, task, this.delayTicks, this.periodTicks);
        } else if (this.delayTicks > 0) {
            handle = this.async
                    ? scheduler.runTaskLaterAsynchronously(plugin, task, this.delayTicks)
                    : scheduler.runTaskLater(plugin, task, this.delayTicks);
        } else {
            handle = this.async
                    ? scheduler.runTaskAsynchronously(plugin, task)
                    : scheduler.runTask(plugin, task);
        }
        task.bind(handle);
        return task;
    }

    private static long toTicks(Duration duration) {
        return Math.max(0L, duration.toMillis() / MILLIS_PER_TICK);
    }

    /** Backing implementation; also the {@link Runnable} handed to the scheduler. */
    private static final class TaskImpl implements Task, Runnable {
        private final Consumer<Task> action;
        private final AtomicBoolean closed = new AtomicBoolean(false);
        private final AtomicLong executions = new AtomicLong();
        private volatile BukkitTask handle;

        TaskImpl(Consumer<Task> action) {
            this.action = action;
        }

        /** Attaches the Bukkit task, cancelling immediately if we were already closed. */
        void bind(BukkitTask handle) {
            this.handle = handle;
            if (this.closed.get()) {
                handle.cancel();
            }
        }

        @Override
        public void run() {
            if (this.closed.get()) {
                return;
            }
            this.executions.incrementAndGet();
            try {
                this.action.accept(this);
            } catch (Throwable t) {
                Euryalus.plugin().getSLF4JLogger().error("Scheduled task threw an exception", t);
            }
        }

        @Override
        public long executions() {
            return this.executions.get();
        }

        @Override
        public void close() {
            if (this.closed.compareAndSet(false, true)) {
                BukkitTask handle = this.handle;
                if (handle != null) {
                    handle.cancel();
                }
            }
        }

        @Override
        public boolean isClosed() {
            return this.closed.get();
        }
    }
}
