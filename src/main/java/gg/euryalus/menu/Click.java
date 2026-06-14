package gg.euryalus.menu;

import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.jetbrains.annotations.NotNull;

/**
 * Describes a click on a {@link Button} within a {@link Menu}.
 */
public final class Click {

    private final Player player;
    private final Menu menu;
    private final int slot;
    private final ClickType type;

    Click(@NotNull Player player, @NotNull Menu menu, int slot, @NotNull ClickType type) {
        this.player = player;
        this.menu = menu;
        this.slot = slot;
        this.type = type;
    }

    /** @return the clicking player */
    @NotNull
    public Player player() {
        return this.player;
    }

    /** @return the menu that was clicked */
    @NotNull
    public Menu menu() {
        return this.menu;
    }

    /** @return the clicked slot */
    public int slot() {
        return this.slot;
    }

    /** @return the raw click type */
    @NotNull
    public ClickType type() {
        return this.type;
    }

    /** @return {@code true} for a left click (including shift-left) */
    public boolean isLeft() {
        return this.type.isLeftClick();
    }

    /** @return {@code true} for a right click (including shift-right) */
    public boolean isRight() {
        return this.type.isRightClick();
    }

    /** @return {@code true} if shift was held */
    public boolean isShift() {
        return this.type.isShiftClick();
    }

    /** Closes the menu for the player. */
    public void close() {
        this.player.closeInventory();
    }
}
