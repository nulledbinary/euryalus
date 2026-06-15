package gg.euryalus.scheduler;

import gg.euryalus.Euryalus;
import io.papermc.paper.threadedregions.scheduler.AsyncScheduler;
import io.papermc.paper.threadedregions.scheduler.EntityScheduler;
import io.papermc.paper.threadedregions.scheduler.GlobalRegionScheduler;
import io.papermc.paper.threadedregions.scheduler.RegionScheduler;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.Duration;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

/**
 * Fluent builder for a scheduled {@link Task}. Obtain one from {@link Schedulers}.
 *
 * <p>Durations are expressed either in server ticks (20 per second) or {@link Duration}s,
 * whichever reads better at the call site.</p>
 *
 * <p><b>Folia.</b> This builder targets Paper's regionised scheduler API, which works identically
 * on ordinary Paper and on Folia &mdash; one jar, both platforms. {@link Schedulers#sync() sync}
 * runs on the {@linkplain GlobalRegionScheduler global region} (server-wide state: config, plugin
 * bookkeeping); {@link Schedulers#async() async} runs on Folia's {@linkplain AsyncScheduler async
 * pool}. Work that touches a specific {@link Entity}/player <b>must</b> use
 * {@link Schedulers#entity(Entity) entity(...)} and work that touches a world location must use
 * {@link Schedulers#region(Location) region(...)}, because on Folia those live on their own region
 * threads and the global thread may not touch them.</p>
 */
public final class TaskBuilder {

    private static final long MILLIS_PER_TICK = 50L;

    /** Which Folia scheduler the work is dispatched to. */
    enum Target { GLOBAL, ASYNC, ENTITY, REGION }

    private final Target target;
    private final Entity entity;       // ENTITY only
    private final Runnable retired;    // ENTITY only: run if the entity is gone before the task fires
    private final World world;         // REGION only
    private final int chunkX;          // REGION only
    private final int chunkZ;          // REGION only

    private long delayTicks = 0L;
    private long periodTicks = -1L;

    private TaskBuilder(Target target, Entity entity, Runnable retired, World world, int chunkX, int chunkZ) {
        this.target = target;
        this.entity = entity;
        this.retired = retired;
        this.world = world;
        this.chunkX = chunkX;
        this.chunkZ = chunkZ;
    }

    static TaskBuilder global(boolean async) {
        return new TaskBuilder(async ? Target.ASYNC : Target.GLOBAL, null, null, null, 0, 0);
    }

    static TaskBuilder forEntity(@NotNull Entity entity, @Nullable Runnable retired) {
        return new TaskBuilder(Target.ENTITY, entity, retired, null, 0, 0);
    }

    static TaskBuilder forRegion(@NotNull World world, int chunkX, int chunkZ) {
        return new TaskBuilder(Target.REGION, null, null, world, chunkX, chunkZ);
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
        task.bind(dispatch(task, Euryalus.plugin()));
        return task;
    }

    /** Submits {@code task} to the right Folia scheduler for this builder's {@link Target}. */
    @Nullable
    private ScheduledTask dispatch(TaskImpl task, Plugin plugin) {
        // Folia rejects a delay/initial-delay below 1 tick on the delayed/fixed-rate forms;
        // a zero delay maps to the "run as soon as possible" form instead.
        boolean repeating = this.periodTicks >= 0;
        long initialTicks = Math.max(1L, this.delayTicks);
        return switch (this.target) {
            case GLOBAL -> {
                GlobalRegionScheduler s = Bukkit.getGlobalRegionScheduler();
                if (repeating) {
                    yield s.runAtFixedRate(plugin, task, initialTicks, this.periodTicks);
                }
                yield this.delayTicks > 0 ? s.runDelayed(plugin, task, this.delayTicks) : s.run(plugin, task);
            }
            case ASYNC -> {
                AsyncScheduler s = Bukkit.getAsyncScheduler();
                if (repeating) {
                    yield s.runAtFixedRate(plugin, task, toMillis(initialTicks),
                            toMillis(this.periodTicks), TimeUnit.MILLISECONDS);
                }
                yield this.delayTicks > 0
                        ? s.runDelayed(plugin, task, toMillis(this.delayTicks), TimeUnit.MILLISECONDS)
                        : s.runNow(plugin, task);
            }
            case ENTITY -> {
                EntityScheduler s = this.entity.getScheduler();
                if (repeating) {
                    yield s.runAtFixedRate(plugin, task, this.retired, initialTicks, this.periodTicks);
                }
                // The entity scheduler has no zero-delay "run now"; run(...) already means next tick.
                yield this.delayTicks > 0
                        ? s.runDelayed(plugin, task, this.retired, this.delayTicks)
                        : s.run(plugin, task, this.retired);
            }
            case REGION -> {
                RegionScheduler s = Bukkit.getRegionScheduler();
                if (repeating) {
                    yield s.runAtFixedRate(plugin, this.world, this.chunkX, this.chunkZ, task,
                            initialTicks, this.periodTicks);
                }
                yield this.delayTicks > 0
                        ? s.runDelayed(plugin, this.world, this.chunkX, this.chunkZ, task, this.delayTicks)
                        : s.run(plugin, this.world, this.chunkX, this.chunkZ, task);
            }
        };
    }

    private static long toTicks(Duration duration) {
        return Math.max(0L, duration.toMillis() / MILLIS_PER_TICK);
    }

    private static long toMillis(long ticks) {
        return Math.max(1L, ticks * MILLIS_PER_TICK);
    }

    /** Backing implementation; also the callback handed to the Folia scheduler. */
    private static final class TaskImpl implements Task, Consumer<ScheduledTask> {
        private final Consumer<Task> action;
        private final AtomicBoolean closed = new AtomicBoolean(false);
        private final AtomicLong executions = new AtomicLong();
        private volatile ScheduledTask handle;

        TaskImpl(Consumer<Task> action) {
            this.action = action;
        }

        /**
         * Attaches the Folia task handle, cancelling immediately if we were already closed. The
         * handle may be {@code null} when an entity was retired before its task could be scheduled.
         */
        void bind(@Nullable ScheduledTask handle) {
            this.handle = handle;
            if (handle != null && this.closed.get()) {
                handle.cancel();
            }
        }

        @Override
        public void accept(ScheduledTask scheduledTask) {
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
                ScheduledTask handle = this.handle;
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
