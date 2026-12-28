package com.aearost.aranarthcore.event.listener;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.event.mob.VillagerDominionDiscount;
import com.aearost.aranarthcore.utils.AfkUtils;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.AranarthiumAppearanceUtils;
import com.aearost.aranarthcore.utils.GodAppleFragmentUtils;
import com.aearost.aranarthcore.utils.PastryUtils;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.BlockInventoryHolder;

/**
 * Centralizes all logic to be called when a player opens an inventory.
 */
public class InventoryOpenEventListener implements Listener {

    public InventoryOpenEventListener(AranarthCore plugin) {
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    @EventHandler
    public void onInventoryOpen(InventoryOpenEvent e) {
        if (e.getPlayer() instanceof Player player) {
            AfkUtils.registerActivity(player);
        }
        // Migrate any old Incantation items found in block containers
        if (e.getInventory().getHolder() instanceof BlockInventoryHolder) {
            AranarthUtils.migrateInventoryEssences(e.getInventory());
        }
        // Give old Aranarthium pieces their set's new worn look, make old God Apple Fragments edible and bring old pastries
        // up to date (block containers and ender chests)
        if (e.getInventory().getHolder() instanceof BlockInventoryHolder || e.getInventory().getType() == InventoryType.ENDER_CHEST) {
            AranarthiumAppearanceUtils.migrateInventory(e.getInventory());
            GodAppleFragmentUtils.migrateInventory(e.getInventory());
            PastryUtils.migrateInventory(e.getInventory());
        }
        new VillagerDominionDiscount().execute(e);
    }
}
