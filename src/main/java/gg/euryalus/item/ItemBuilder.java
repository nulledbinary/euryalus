package gg.euryalus.item;

import gg.euryalus.text.Text;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Fluent {@link ItemStack} builder using Adventure components for display text.
 *
 * <pre>{@code
 * ItemStack icon = ItemBuilder.of(Material.DIAMOND_SWORD)
 *     .name("<aqua>Frostbrand")
 *     .lore("<gray>A blade of pure ice.", "", "<yellow>Click to equip")
 *     .glow()
 *     .build();
 * }</pre>
 */
public final class ItemBuilder {

    /**
     * @param material the item material
     * @return a new builder
     */
    @NotNull
    public static ItemBuilder of(@NotNull Material material) {
        return new ItemBuilder(new ItemStack(material));
    }

    /**
     * @param item an existing stack to copy and modify
     * @return a new builder
     */
    @NotNull
    public static ItemBuilder of(@NotNull ItemStack item) {
        return new ItemBuilder(item.clone());
    }

    private final ItemStack item;
    private final ItemMeta meta;

    private ItemBuilder(ItemStack item) {
        this.item = item;
        this.meta = item.getItemMeta();
    }

    /**
     * @param amount the stack size
     * @return this builder
     */
    @NotNull
    public ItemBuilder amount(int amount) {
        this.item.setAmount(amount);
        return this;
    }

    /**
     * Sets the display name from a MiniMessage string (rendered non-italic).
     *
     * @param miniMessage the markup
     * @param resolvers   optional tag resolvers
     * @return this builder
     */
    @NotNull
    public ItemBuilder name(@NotNull String miniMessage, @NotNull TagResolver... resolvers) {
        return name(Text.item(miniMessage, resolvers));
    }

    /**
     * Sets the display name from a component.
     *
     * @param component the name
     * @return this builder
     */
    @NotNull
    public ItemBuilder name(@NotNull Component component) {
        if (this.meta != null) {
            this.meta.displayName(component);
        }
        return this;
    }

    /**
     * Sets the lore from MiniMessage strings (each rendered non-italic).
     *
     * @param lines the lore lines
     * @return this builder
     */
    @NotNull
    public ItemBuilder lore(@NotNull String... lines) {
        List<Component> components = new ArrayList<>(lines.length);
        for (String line : lines) {
            components.add(Text.item(line));
        }
        return lore(components);
    }

    /**
     * Sets the lore from components.
     *
     * @param lines the lore lines
     * @return this builder
     */
    @NotNull
    public ItemBuilder lore(@NotNull List<Component> lines) {
        if (this.meta != null) {
            this.meta.lore(lines);
        }
        return this;
    }

    /**
     * Appends one or more MiniMessage lore lines to the existing lore.
     *
     * @param lines the lore lines
     * @return this builder
     */
    @NotNull
    public ItemBuilder addLore(@NotNull String... lines) {
        if (this.meta != null) {
            List<Component> current = this.meta.hasLore() && this.meta.lore() != null
                    ? new ArrayList<>(this.meta.lore())
                    : new ArrayList<>();
            for (String line : lines) {
                current.add(Text.item(line));
            }
            this.meta.lore(current);
        }
        return this;
    }

    /**
     * @param enchantment the enchantment
     * @param level       the level
     * @return this builder
     */
    @NotNull
    public ItemBuilder enchant(@NotNull Enchantment enchantment, int level) {
        if (this.meta != null) {
            this.meta.addEnchant(enchantment, level, true);
        }
        return this;
    }

    /**
     * @param flags item flags to hide (attributes, enchants, …)
     * @return this builder
     */
    @NotNull
    public ItemBuilder flags(@NotNull ItemFlag... flags) {
        if (this.meta != null) {
            this.meta.addItemFlags(flags);
        }
        return this;
    }

    /**
     * Hides every tooltip section (enchants, attributes, etc.).
     *
     * @return this builder
     */
    @NotNull
    public ItemBuilder hideAllFlags() {
        return flags(ItemFlag.values());
    }

    /**
     * Applies the enchant glint without showing an enchantment in the tooltip.
     *
     * @return this builder
     */
    @NotNull
    public ItemBuilder glow() {
        return enchant(Enchantment.UNBREAKING, 1).flags(ItemFlag.HIDE_ENCHANTS);
    }

    /**
     * @param unbreakable whether the item should be unbreakable
     * @return this builder
     */
    @NotNull
    public ItemBuilder unbreakable(boolean unbreakable) {
        if (this.meta != null) {
            this.meta.setUnbreakable(unbreakable);
        }
        return this;
    }

    /**
     * @param data the custom model data value
     * @return this builder
     */
    @NotNull
    public ItemBuilder customModelData(int data) {
        if (this.meta != null) {
            this.meta.setCustomModelData(data);
        }
        return this;
    }

    /**
     * Escape hatch for meta operations the builder doesn't cover directly.
     *
     * @param consumer the meta mutation
     * @return this builder
     */
    @NotNull
    public ItemBuilder modify(@NotNull Consumer<ItemMeta> consumer) {
        if (this.meta != null) {
            consumer.accept(this.meta);
        }
        return this;
    }

    /**
     * @return the finished item stack
     */
    @NotNull
    public ItemStack build() {
        if (this.meta != null) {
            this.item.setItemMeta(this.meta);
        }
        return this.item;
    }
}
