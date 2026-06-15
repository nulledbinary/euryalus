package gg.euryalus.scheduler;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.Duration;
import java.util.function.Consumer;

/**
 * Entry point for scheduling work, wrapping Paper's regionised scheduler in a fluent,
 * handle-returning API that behaves the same on ordinary Paper and on Folia.
 *
 * <pre>{@code
 * Schedulers.sync().run(() -> ...);                       // global region (server-wide state)
 * Schedulers.async().after(Duration.ofSeconds(5)).run(); // later, off-thread
 * Schedulers.entity(player).run(() -> player.setHealth(20)); // on the player's region thread
 * Schedulers.region(loc).run(() -> loc.getBlock().setType(AIR)); // on the location's region
 * Schedulers.sync().every(20).run(task -> {              // every second, self-cancelling
 *     if (done) task.cancel();
 * });
 * }</pre>
 *
 * <p><b>Folia thread-ownership.</b> On Folia each region (and each entity) is ticked on its own
 * thread, so the target matters for correctness, not just performance:</p>
 * <ul>
 *   <li>{@link #sync()} &mdash; the global region: safe for server-wide state, <em>not</em> for
 *       touching entities or world blocks.</li>
 *   <li>{@link #entity(Entity)} &mdash; the thread that owns a given entity/player; required for any
 *       access to that entity (health, inventory, permissions, teleport).</li>
 *   <li>{@link #region(Location)} &mdash; the thread that owns a world location; required for block
 *       and chunk access.</li>
 *   <li>{@link #async()} &mdash; off the region threads entirely (I/O, database, web).</li>
 * </ul>
 * On plain Paper all four resolve to the expected main-thread/async behaviour, so call sites need
 * no platform branching.
 */
public final class Schedulers {

    private static final boolean FOLIA = detectFolia();

    private Schedulers() {
    }

    /**
     * @return {@code true} if running on Folia (regionised threading), {@code false} on Paper/Spigot
     */
    public static boolean isFolia() {
        return FOLIA;
    }

    private static boolean detectFolia() {
        try {
            Class.forName("io.papermc.paper.threadedregions.RegionizedServer");
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }

    /**
     * @return a builder for tasks that run on the global region (server-wide state). On Folia this
     *         thread must not touch entities or world blocks &mdash; use {@link #entity(Entity)} or
     *         {@link #region(Location)} for those.
     */
    @NotNull
    public static TaskBuilder sync() {
        return TaskBuilder.global(false);
    }

    /**
     * @return a builder for tasks that run off the main/region threads (I/O, database, web)
     */
    @NotNull
    public static TaskBuilder async() {
        return TaskBuilder.global(true);
    }

    /**
     * @param entity the entity whose region thread the task must run on
     * @return a builder for tasks that touch {@code entity} (its inventory, health, permissions, …)
     */
    @NotNull
    public static TaskBuilder entity(@NotNull Entity entity) {
        return TaskBuilder.forEntity(entity, null);
    }

    /**
     * @param entity  the entity whose region thread the task must run on
     * @param retired run instead of the task if the entity is removed before it can execute
     * @return a builder for tasks that touch {@code entity}
     */
    @NotNull
    public static TaskBuilder entity(@NotNull Entity entity, @Nullable Runnable retired) {
        return TaskBuilder.forEntity(entity, retired);
    }

    /**
     * @param location the world location whose region thread the task must run on
     * @return a builder for tasks that touch blocks/chunks at {@code location}
     */
    @NotNull
    public static TaskBuilder region(@NotNull Location location) {
        return TaskBuilder.forRegion(location.getWorld(), location.getBlockX() >> 4, location.getBlockZ() >> 4);
    }

    /**
     * @param world  the world owning the region
     * @param chunkX the chunk X coordinate
     * @param chunkZ the chunk Z coordinate
     * @return a builder for tasks that touch the region owning the given chunk
     */
    @NotNull
    public static TaskBuilder region(@NotNull World world, int chunkX, int chunkZ) {
        return TaskBuilder.forRegion(world, chunkX, chunkZ);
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
