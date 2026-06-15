package gg.euryalus.storage;

import org.jetbrains.annotations.NotNull;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.Driver;
import java.sql.SQLException;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.Properties;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;

/**
 * A small, dependency-free JDBC connection pool.
 *
 * <p>Euryalus' core database facility: built from the ground up on {@code java.sql} alone, with
 * no third-party pooling library. Physical connections are created lazily up to a maximum,
 * handed out as proxies whose {@link Connection#close()} returns them to the pool instead of
 * closing them, validated before reuse, and retired once they exceed a maximum lifetime.</p>
 *
 * <p>The JDBC driver is loaded reflectively from this class's own classloader, so the driver
 * artifact only needs to be on the core's runtime classpath (declared in the core's
 * {@code plugin.yml} {@code libraries:} block) — callers never compile against it.</p>
 *
 * <pre>{@code
 * var pool = new ConnectionPool(new ConnectionPool.Settings(
 *         "jdbc:mysql://localhost:3306/euryalus?useSSL=false",
 *         "user", "pass", "com.mysql.cj.jdbc.Driver", 10, 5000L, 1_800_000L));
 * try (Connection c = pool.getConnection(); var ps = c.prepareStatement("SELECT 1")) {
 *     ps.execute();
 * }
 * }</pre>
 */
public final class ConnectionPool implements AutoCloseable {

    /**
     * Pool configuration.
     *
     * @param jdbcUrl             the full JDBC URL
     * @param username            the database user
     * @param password            the database password
     * @param driverClassName     the JDBC driver class to load reflectively
     * @param maximumPoolSize     the most physical connections to keep open at once
     * @param connectionTimeoutMs how long {@link #getConnection()} waits for a free connection
     * @param maxLifetimeMs       how long a physical connection may live before being retired
     */
    public record Settings(
            @NotNull String jdbcUrl,
            @NotNull String username,
            @NotNull String password,
            @NotNull String driverClassName,
            int maximumPoolSize,
            long connectionTimeoutMs,
            long maxLifetimeMs) {
    }

    /** A physical connection plus the instant it was opened, for lifetime tracking. */
    private static final class Pooled {
        final Connection connection;
        final long createdAt;

        Pooled(Connection connection) {
            this.connection = connection;
            this.createdAt = System.currentTimeMillis();
        }
    }

    private final Settings settings;
    private final Driver driver;
    private final Properties connectionProperties;

    private final ReentrantLock lock = new ReentrantLock();
    private final Condition released = this.lock.newCondition();
    private final Deque<Pooled> idle = new ArrayDeque<>();
    /** Every physical connection currently borrowed, so the pool can be sized and drained. */
    private final Set<Connection> leased = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
    private int total;
    private boolean closed;

    /**
     * Loads the driver and prepares the pool. No physical connection is opened here; the first
     * is created on the first {@link #getConnection()} call.
     *
     * @throws SQLException if the driver class can't be loaded or instantiated
     */
    public ConnectionPool(@NotNull Settings settings) throws SQLException {
        this.settings = settings;
        try {
            Class<?> driverClass = Class.forName(settings.driverClassName(), true, getClass().getClassLoader());
            this.driver = (Driver) driverClass.getDeclaredConstructor().newInstance();
        } catch (ReflectiveOperationException e) {
            throw new SQLException("Could not load JDBC driver " + settings.driverClassName(), e);
        }
        this.connectionProperties = new Properties();
        this.connectionProperties.setProperty("user", settings.username());
        this.connectionProperties.setProperty("password", settings.password());
    }

    /**
     * Borrows a connection from the pool, opening a new one if capacity allows or waiting (up to
     * the configured timeout) for one to be returned. {@code close()} on the returned connection
     * releases it back to the pool rather than closing the underlying socket.
     *
     * @throws SQLException if the pool is closed, the wait times out, or a connection can't open
     */
    @NotNull
    public Connection getConnection() throws SQLException {
        this.lock.lock();
        try {
            long deadlineNanos = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(this.settings.connectionTimeoutMs());
            while (true) {
                if (this.closed) {
                    throw new SQLException("Connection pool is closed");
                }
                Pooled reusable = takeValidIdle();
                if (reusable != null) {
                    return lease(reusable);
                }
                if (this.total < this.settings.maximumPoolSize()) {
                    return lease(open());
                }
                long waitNanos = deadlineNanos - System.nanoTime();
                if (waitNanos <= 0L) {
                    throw new SQLException("Timed out waiting for a database connection after "
                            + this.settings.connectionTimeoutMs() + "ms");
                }
                try {
                    this.released.awaitNanos(waitNanos);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new SQLException("Interrupted while waiting for a database connection", e);
                }
            }
        } finally {
            this.lock.unlock();
        }
    }

    /** Drains the idle set and marks the pool closed; leased connections close on return. */
    @Override
    public void close() {
        this.lock.lock();
        try {
            this.closed = true;
            for (Pooled pooled : this.idle) {
                closeQuietly(pooled.connection);
                this.total--;
            }
            this.idle.clear();
            this.released.signalAll();
        } finally {
            this.lock.unlock();
        }
    }

    // ---- internals (all called under the lock unless noted) ---------------------

    private Pooled takeValidIdle() {
        while (!this.idle.isEmpty()) {
            Pooled candidate = this.idle.poll();
            if (isExpired(candidate) || !isValid(candidate.connection)) {
                closeQuietly(candidate.connection);
                this.total--;
                continue;
            }
            return candidate;
        }
        return null;
    }

    private Pooled open() throws SQLException {
        Connection physical = this.driver.connect(this.settings.jdbcUrl(), this.connectionProperties);
        if (physical == null) {
            throw new SQLException("JDBC driver rejected URL: " + this.settings.jdbcUrl());
        }
        this.total++;
        return new Pooled(physical);
    }

    private Connection lease(Pooled pooled) {
        this.leased.add(pooled.connection);
        return wrap(pooled);
    }

    private void release(Pooled pooled) {
        this.lock.lock();
        try {
            this.leased.remove(pooled.connection);
            if (this.closed || isExpired(pooled)) {
                closeQuietly(pooled.connection);
                this.total--;
            } else {
                this.idle.offer(pooled);
            }
            this.released.signal();
        } finally {
            this.lock.unlock();
        }
    }

    private boolean isExpired(Pooled pooled) {
        long lifetime = this.settings.maxLifetimeMs();
        return lifetime > 0L && System.currentTimeMillis() - pooled.createdAt >= lifetime;
    }

    private static boolean isValid(Connection connection) {
        try {
            return connection.isValid(1);
        } catch (SQLException e) {
            return false;
        }
    }

    private static void closeQuietly(Connection connection) {
        try {
            connection.close();
        } catch (SQLException ignored) {
            // best effort
        }
    }

    /**
     * Wraps a pooled connection in a proxy that intercepts {@code close()} (return to pool) and
     * {@code isClosed()} (report released), delegating everything else to the physical connection.
     */
    private Connection wrap(Pooled pooled) {
        InvocationHandler handler = new InvocationHandler() {
            private boolean returned;

            @Override
            public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
                switch (method.getName()) {
                    case "close" -> {
                        if (!this.returned) {
                            this.returned = true;
                            release(pooled);
                        }
                        return null;
                    }
                    case "isClosed" -> {
                        return this.returned || pooled.connection.isClosed();
                    }
                    case "unwrap" -> {
                        return pooled.connection;
                    }
                    default -> {
                        if (this.returned) {
                            throw new SQLException("Connection has been returned to the pool");
                        }
                        try {
                            return method.invoke(pooled.connection, args);
                        } catch (java.lang.reflect.InvocationTargetException e) {
                            throw e.getCause();
                        }
                    }
                }
            }
        };
        return (Connection) Proxy.newProxyInstance(
                getClass().getClassLoader(), new Class<?>[]{Connection.class}, handler);
    }
}
