package gg.euryalus.menu;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.InventoryHolder;

/**
 * Routes inventory events to the {@link Menu} that owns them. Registered once by the
 * core; menus need no listener of their own.
 */
public final class MenuListener implements Listener {

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        InventoryHolder holder = event.getInventory().getHolder();
        if (!(holder instanceof Menu menu)) {
            return;
        }
        // Cancel everything affecting the menu, including shift-clicks from the player's
        // own inventory, so items can never be removed or inserted.
        event.setCancelled(true);

        if (event.getClickedInventory() != null
                && event.getClickedInventory().equals(event.getInventory())
                && event.getWhoClicked() instanceof Player player) {
            menu.handleClick(player, event.getSlot(), event.getClick());
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getInventory().getHolder() instanceof Menu) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (event.getInventory().getHolder() instanceof Menu menu
                && event.getPlayer() instanceof Player player) {
            menu.handleClose(player);
        }
    }
}
