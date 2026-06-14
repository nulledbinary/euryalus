package gg.euryalus.menu;

import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

/**
 * A clickable (or purely decorative) icon within a {@link Menu}.
 */
public final class Button {

    /**
     * A decorative button with no click behaviour.
     *
     * @param icon the icon
     * @return a new button
     */
    @NotNull
    public static Button of(@NotNull ItemStack icon) {
        return new Button(icon, null);
    }

    /**
     * A button with a click handler.
     *
     * @param icon    the icon
     * @param onClick the click handler
     * @return a new button
     */
    @NotNull
    public static Button of(@NotNull ItemStack icon, @NotNull Consumer<Click> onClick) {
        return new Button(icon, onClick);
    }

    private final ItemStack icon;
    private final Consumer<Click> onClick;

    private Button(ItemStack icon, Consumer<Click> onClick) {
        this.icon = icon;
        this.onClick = onClick;
    }

    /** @return the icon shown in the slot */
    @NotNull
    public ItemStack icon() {
        return this.icon;
    }

    /** Dispatches a click to this button's handler, if any. */
    void click(@NotNull Click click) {
        if (this.onClick != null) {
            this.onClick.accept(click);
        }
    }

    /** @return the click handler, or {@code null} if decorative */
    @Nullable
    Consumer<Click> handler() {
        return this.onClick;
    }
}
