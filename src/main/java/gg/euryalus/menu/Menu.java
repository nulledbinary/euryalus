package gg.euryalus.menu;

import gg.euryalus.text.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Base class for an inventory-backed GUI.
 *
 * <p>A menu owns its inventory via {@link InventoryHolder}, so the global
 * {@link MenuListener} can route clicks back to it without external maps. Clicks inside
 * the menu are cancelled automatically; buttons run their handlers.</p>
 *
 * <pre>{@code
 * class Confirm extends Menu {
 *     Confirm() { super("<red>Are you sure?", 3); }
 *     protected void build(Player viewer) {
 *         setButton(11, Button.of(ItemBuilder.of(Material.LIME_WOOL).name("<green>Yes").build(),
 *                                  click -> { doThing(); click.close(); }));
 *         setButton(15, Button.of(ItemBuilder.of(Material.RED_WOOL).name("<red>No").build(),
 *                                  Click::close));
 *     }
 * }
 * new Confirm().open(player);
 * }</pre>
 */
public abstract class Menu implements InventoryHolder {

    private final Component title;
    private final int size;
    private final Map<Integer, Button> buttons = new HashMap<>();
    private Consumer<Player> closeHandler;
    private Inventory inventory;

    /**
     * @param title the menu title
     * @param rows  the number of rows (1&ndash;6); the inventory holds {@code rows * 9} slots
     */
    protected Menu(@NotNull Component title, int rows) {
        if (rows < 1 || rows > 6) {
            throw new IllegalArgumentException("rows must be between 1 and 6, got " + rows);
        }
        this.title = title;
        this.size = rows * 9;
    }

    /**
     * @param titleMiniMessage the menu title as MiniMessage markup
     * @param rows             the number of rows (1&ndash;6)
     */
    protected Menu(@NotNull String titleMiniMessage, int rows) {
        this(Text.mini(titleMiniMessage), rows);
    }

    /**
     * Populates the menu for the given viewer. Called every time the menu is opened or
     * {@linkplain #refresh() refreshed}. Set buttons here.
     *
     * @param viewer the player the menu is being built for
     */
    protected abstract void build(@NotNull Player viewer);

    /**
     * Places a button at a slot.
     *
     * @param slot   the slot index
     * @param button the button
     */
    protected void setButton(int slot, @NotNull Button button) {
        if (slot >= 0 && slot < this.size) {
            this.buttons.put(slot, button);
        }
    }

    /**
     * Fills every currently-empty slot with a decorative button.
     *
     * @param filler the filler icon
     */
    protected void fill(@NotNull ItemStack filler) {
        Button button = Button.of(filler);
        for (int slot = 0; slot < this.size; slot++) {
            this.buttons.putIfAbsent(slot, button);
        }
    }

    /**
     * Lines the outer border of the menu with a decorative button.
     *
     * @param border the border icon
     */
    protected void border(@NotNull ItemStack border) {
        Button button = Button.of(border);
        int rows = this.size / 9;
        for (int col = 0; col < 9; col++) {
            this.buttons.putIfAbsent(col, button);
            this.buttons.putIfAbsent((rows - 1) * 9 + col, button);
        }
        for (int row = 0; row < rows; row++) {
            this.buttons.putIfAbsent(row * 9, button);
            this.buttons.putIfAbsent(row * 9 + 8, button);
        }
    }

    /**
     * Sets a handler invoked when the player closes the menu.
     *
     * @param handler the close handler
     */
    protected void onClose(@NotNull Consumer<Player> handler) {
        this.closeHandler = handler;
    }

    /**
     * Opens the menu for a player, building and rendering its contents.
     *
     * @param player the viewer
     */
    public void open(@NotNull Player player) {
        this.inventory = Bukkit.createInventory(this, this.size, this.title);
        this.buttons.clear();
        build(player);
        render();
        player.openInventory(this.inventory);
    }

    /**
     * Rebuilds and re-renders the menu in place (without reopening the window). Safe to
     * call only while the menu is open.
     */
    public void refresh() {
        if (this.inventory == null) {
            return;
        }
        this.buttons.clear();
        for (var viewer : this.inventory.getViewers()) {
            if (viewer instanceof Player player) {
                build(player);
                break;
            }
        }
        render();
    }

    private void render() {
        this.inventory.clear();
        for (Map.Entry<Integer, Button> entry : this.buttons.entrySet()) {
            this.inventory.setItem(entry.getKey(), entry.getValue().icon());
        }
    }

    void handleClick(@NotNull Player player, int slot, @NotNull ClickType type) {
        Button button = this.buttons.get(slot);
        if (button != null) {
            button.click(new Click(player, this, slot, type));
        }
    }

    void handleClose(@NotNull Player player) {
        if (this.closeHandler != null) {
            this.closeHandler.accept(player);
        }
    }

    /**
     * @return the backing inventory, or {@code null} if the menu has never been opened
     */
    @Nullable
    @Override
    public Inventory getInventory() {
        return this.inventory;
    }
}
