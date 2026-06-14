package gg.euryalus.plugin;

import gg.euryalus.terminable.Terminable;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Owns the {@link Module}s of a single {@link EuryalusPlugin} and drives their
 * lifecycle.
 *
 * <p>Modules are enabled in registration order and disabled in the exact reverse,
 * mirroring how dependencies tend to layer. Registering a module also calls its
 * {@link Module#onLoad() onLoad} hook immediately.</p>
 */
public final class ModuleManager implements Terminable {

    private final EuryalusPlugin plugin;
    private final Map<Class<? extends Module>, Module> modules = new LinkedHashMap<>();
    private final List<Module> enabled = new ArrayList<>();
    private boolean closed;

    ModuleManager(@NotNull EuryalusPlugin plugin) {
        this.plugin = plugin;
    }

    /**
     * Registers a module and runs its {@link Module#onLoad() load} hook. Registration
     * order determines enable order.
     *
     * @param module the module to register
     * @param <M>    the module type
     * @return the registered module
     */
    @NotNull
    public <M extends Module> M register(@NotNull M module) {
        if (this.modules.containsKey(module.getClass())) {
            throw new IllegalStateException("Module already registered: " + module.getClass().getName());
        }
        if (module instanceof AbstractModule abstractModule) {
            abstractModule.attach(this.plugin);
        }
        this.modules.put(module.getClass(), module);
        try {
            module.onLoad();
        } catch (Throwable t) {
            this.plugin.getSLF4JLogger().error("Failed to load module {}", module.name(), t);
        }
        return module;
    }

    /** Enables every registered module, in registration order. */
    public void enableAll() {
        for (Module module : this.modules.values()) {
            if (this.enabled.contains(module)) {
                continue;
            }
            try {
                module.onEnable();
                this.enabled.add(module);
                this.plugin.getSLF4JLogger().info("Enabled module {}", module.name());
            } catch (Throwable t) {
                this.plugin.getSLF4JLogger().error("Failed to enable module {}", module.name(), t);
            }
        }
    }

    /** Disables every enabled module, in reverse registration order. */
    public void disableAll() {
        List<Module> reversed = new ArrayList<>(this.enabled);
        Collections.reverse(reversed);
        for (Module module : reversed) {
            try {
                module.onDisable();
            } catch (Throwable t) {
                this.plugin.getSLF4JLogger().error("Error disabling module {}", module.name(), t);
            } finally {
                if (module instanceof AbstractModule abstractModule) {
                    abstractModule.release();
                }
            }
        }
        this.enabled.clear();
    }

    /**
     * @param type the module class
     * @param <M>  the module type
     * @return the registered module of that type, if present
     */
    @NotNull
    @SuppressWarnings("unchecked")
    public <M extends Module> Optional<M> get(@NotNull Class<M> type) {
        return Optional.ofNullable((M) this.modules.get(type));
    }

    /**
     * @return an immutable snapshot of all registered modules, in registration order
     */
    @NotNull
    public List<Module> all() {
        return List.copyOf(this.modules.values());
    }

    @Override
    public void close() {
        if (this.closed) {
            return;
        }
        this.closed = true;
        disableAll();
        this.modules.clear();
    }

    @Override
    public boolean isClosed() {
        return this.closed;
    }
}
