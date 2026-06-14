package gg.euryalus.config;

import gg.euryalus.text.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * A managed YAML configuration file.
 *
 * <p>On creation the file is materialised in the plugin's data folder &mdash; copied
 * from the bundled jar resource of the same name if one exists, otherwise created
 * empty. Defaults from that bundled resource remain available, so newly added keys
 * resolve even against an older on-disk file.</p>
 *
 * <pre>{@code
 * ConfigFile config = ConfigFile.of(plugin, "config.yml");
 * String motd = config.getString("motd", "Welcome");
 * config.set("seen", true);
 * config.save();
 * }</pre>
 */
public final class ConfigFile {

    /**
     * Loads (creating if necessary) a config file in the plugin's data folder.
     *
     * @param plugin   the owning plugin
     * @param fileName the file name, relative to the data folder (e.g. {@code "config.yml"})
     * @return the loaded config
     */
    @NotNull
    public static ConfigFile of(@NotNull Plugin plugin, @NotNull String fileName) {
        return new ConfigFile(plugin, fileName);
    }

    private final Plugin plugin;
    private final String resourceName;
    private final File file;
    private YamlConfiguration config;

    private ConfigFile(Plugin plugin, String fileName) {
        this.plugin = plugin;
        this.resourceName = fileName;
        this.file = new File(plugin.getDataFolder(), fileName);
        materialise();
        reload();
    }

    private void materialise() {
        if (this.file.exists()) {
            return;
        }
        if (this.plugin.getResource(this.resourceName) != null) {
            this.plugin.saveResource(this.resourceName, false);
            return;
        }
        File parent = this.file.getParentFile();
        if (parent != null) {
            parent.mkdirs();
        }
        try {
            this.file.createNewFile();
        } catch (IOException e) {
            throw new IllegalStateException("Could not create config file " + this.file, e);
        }
    }

    /** Reloads values from disk, discarding any unsaved in-memory changes. */
    public void reload() {
        this.config = YamlConfiguration.loadConfiguration(this.file);
        InputStream bundled = this.plugin.getResource(this.resourceName);
        if (bundled != null) {
            this.config.setDefaults(YamlConfiguration.loadConfiguration(
                    new InputStreamReader(bundled, StandardCharsets.UTF_8)));
        }
    }

    /** Persists in-memory changes to disk. */
    public void save() {
        try {
            this.config.save(this.file);
        } catch (IOException e) {
            this.plugin.getSLF4JLogger().error("Could not save config file {}", this.file, e);
        }
    }

    /**
     * @return the underlying Bukkit configuration for advanced use
     */
    @NotNull
    public YamlConfiguration raw() {
        return this.config;
    }

    /**
     * @param path the dotted config path
     * @param def  the fallback value
     * @return the string at {@code path}, or {@code def}
     */
    @NotNull
    public String getString(@NotNull String path, @NotNull String def) {
        return this.config.getString(path, def);
    }

    /**
     * @param path the dotted config path
     * @param def  the fallback value
     * @return the int at {@code path}, or {@code def}
     */
    public int getInt(@NotNull String path, int def) {
        return this.config.getInt(path, def);
    }

    /**
     * @param path the dotted config path
     * @param def  the fallback value
     * @return the boolean at {@code path}, or {@code def}
     */
    public boolean getBoolean(@NotNull String path, boolean def) {
        return this.config.getBoolean(path, def);
    }

    /**
     * @param path the dotted config path
     * @param def  the fallback value
     * @return the double at {@code path}, or {@code def}
     */
    public double getDouble(@NotNull String path, double def) {
        return this.config.getDouble(path, def);
    }

    /**
     * Reads a MiniMessage string and parses it into a component.
     *
     * @param path the dotted config path
     * @return the parsed component, or {@code null} if the path is unset
     */
    @Nullable
    public Component getComponent(@NotNull String path) {
        String value = this.config.getString(path);
        return value == null ? null : Text.mini(value);
    }

    /**
     * Reads a list of MiniMessage strings (e.g. item lore) and parses each one.
     *
     * @param path the dotted config path
     * @return the parsed components; empty if the path is unset
     */
    @NotNull
    public List<Component> getComponentList(@NotNull String path) {
        List<Component> out = new ArrayList<>();
        for (String line : this.config.getStringList(path)) {
            out.add(Text.item(line));
        }
        return out;
    }

    /**
     * Sets a value in memory. Call {@link #save()} to persist.
     *
     * @param path  the dotted config path
     * @param value the value
     */
    public void set(@NotNull String path, @Nullable Object value) {
        this.config.set(path, value);
    }
}
