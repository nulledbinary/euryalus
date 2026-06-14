package gg.euryalus.cooldown;

import org.jetbrains.annotations.NotNull;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A keyed cooldown tracker of fixed duration.
 *
 * <p>Typical use keys on a player's {@link java.util.UUID} to gate an ability:</p>
 *
 * <pre>{@code
 * Cooldowns<UUID> ability = Cooldowns.of(Duration.ofSeconds(5));
 * if (!ability.testAndReset(player.getUniqueId())) {
 *     player.sendMessage("On cooldown for " + ability.remaining(player.getUniqueId()).toSeconds() + "s");
 *     return;
 * }
 * // ...fire the ability
 * }</pre>
 *
 * @param <K> the cooldown key type
 */
public final class Cooldowns<K> {

    /**
     * @param duration the cooldown length
     * @param <K>      the key type
     * @return a new cooldown tracker
     */
    @NotNull
    public static <K> Cooldowns<K> of(@NotNull Duration duration) {
        return new Cooldowns<>(duration.toMillis());
    }

    private final Map<K, Long> expiry = new ConcurrentHashMap<>();
    private final long durationMillis;

    private Cooldowns(long durationMillis) {
        this.durationMillis = durationMillis;
    }

    /**
     * @param key the key
     * @return {@code true} if the key is ready (not on cooldown)
     */
    public boolean isReady(@NotNull K key) {
        Long until = this.expiry.get(key);
        return until == null || System.currentTimeMillis() >= until;
    }

    /**
     * @param key the key
     * @return {@code true} if the key is currently on cooldown
     */
    public boolean isOnCooldown(@NotNull K key) {
        return !isReady(key);
    }

    /**
     * Starts (or restarts) the cooldown for a key.
     *
     * @param key the key
     */
    public void reset(@NotNull K key) {
        this.expiry.put(key, System.currentTimeMillis() + this.durationMillis);
    }

    /**
     * Atomically checks readiness and, if ready, starts the cooldown.
     *
     * @param key the key
     * @return {@code true} if the key was ready (and the cooldown has now started)
     */
    public boolean testAndReset(@NotNull K key) {
        long now = System.currentTimeMillis();
        boolean[] wasReady = {false};
        // compute is atomic on a ConcurrentHashMap, so the check-and-set can't race.
        this.expiry.compute(key, (k, until) -> {
            if (until == null || now >= until) {
                wasReady[0] = true;
                return now + this.durationMillis;
            }
            return until;
        });
        return wasReady[0];
    }

    /**
     * @param key the key
     * @return the time remaining, or {@link Duration#ZERO} if ready
     */
    @NotNull
    public Duration remaining(@NotNull K key) {
        Long until = this.expiry.get(key);
        if (until == null) {
            return Duration.ZERO;
        }
        long remaining = until - System.currentTimeMillis();
        return remaining <= 0 ? Duration.ZERO : Duration.ofMillis(remaining);
    }

    /**
     * Clears the cooldown for a single key.
     *
     * @param key the key
     */
    public void clear(@NotNull K key) {
        this.expiry.remove(key);
    }

    /** Clears every cooldown. */
    public void clearAll() {
        this.expiry.clear();
    }
}
