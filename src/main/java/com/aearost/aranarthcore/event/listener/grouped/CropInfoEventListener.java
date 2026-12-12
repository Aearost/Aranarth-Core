package com.aearost.aranarthcore.event.listener.grouped;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.items.produce.Produce;
import com.aearost.aranarthcore.utils.CropUtils;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.Objects;

/**
 * Updates crop seed item lore to show the current month's grow speed and yield
 * modifiers whenever seeds enter or become visible in a player's inventory.
 * This keeps the displayed values seamlessly current with the active month.
 */
public class CropInfoEventListener implements Listener {

    public CropInfoEventListener(AranarthCore plugin) {
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    /**
     * Adds the seed lore to a container's contents when a player opens it, so they stack with the seeds in the
     * player's own inventory when shift-clicked across.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onInventoryOpen(InventoryOpenEvent e) {
        if (!(e.getPlayer() instanceof Player player) || !isContainer(e.getInventory())) {
            return;
        }

        CropUtils.refreshInventory(e.getInventory(), player.getWorld());
    }

    /**
     * Removes the seed lore when the last viewer closes a non-player inventory.
     *
     * @param e The event.
     */
    @EventHandler
    public void onInventoryClose(InventoryCloseEvent e) {
        if (!(e.getPlayer() instanceof Player) || e.getInventory().getType() == InventoryType.PLAYER) {
            return;
        }
        // Another player still has it open, and stripping now would stop their shift-clicks from stacking
        if (e.getInventory().getViewers().size() > 1) {
            return;
        }

        ItemStack[] contents = e.getInventory().getContents();
        for (int i = 0; i < contents.length; i++) {
            ItemStack noLore = withoutLore(contents[i]);
            if (Objects.nonNull(noLore)) {
                e.getInventory().setItem(i, noLore);
            }
        }
    }

    /**
     * Determines if the inventory belongs to a real block or entity, so plugin GUIs keep their own icon lore.
     *
     * @param inventory The inventory.
     * @return True if the inventory is a world container.
     */
    private static boolean isContainer(Inventory inventory) {
        return inventory.getType() != InventoryType.PLAYER && Objects.nonNull(inventory.getLocation());
    }

    /**
     * Removes the seed lore when an item enters a hopper, allowing sorting systems to work.
     */
    @EventHandler
    public void onHopperEnter(InventoryMoveItemEvent e) {
        if (e.getDestination().getType() == InventoryType.HOPPER) {
            ItemStack noLore = withoutLore(e.getItem());
            if (Objects.nonNull(noLore)) {
                e.setItem(noLore);
            }
        }
    }

    /**
     * Provides the seed or produce without its seasonal lore.
     *
     * @param item The item.
     * @return The item without lore, or null if the item never shows seasonal lore.
     */
    private static ItemStack withoutLore(ItemStack item) {
        if (Objects.isNull(item)) {
            return null;
        }
        if (Objects.nonNull(Produce.getType(item))) {
            return CropUtils.hasSeasonalLore(item) ? Produce.withoutLore(item) : null;
        }
        if (!CropUtils.isCropSeed(item.getType())) {
            return null;
        }
        ItemStack noLore = new ItemStack(item.getType());
        noLore.setAmount(item.getAmount());
        return noLore;
    }
}

