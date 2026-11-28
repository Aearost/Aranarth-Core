package com.aearost.aranarthcore.event.player;

import com.aearost.aranarthcore.gui.GuiFletchingTable;
import com.aearost.aranarthcore.utils.Lang;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.MenuType;

import java.util.Objects;

/**
 * Handles the teleport logic for the different kinds of tables.
 */
public class GuiTablesClick {

    public void execute(InventoryClickEvent e) {
        // If the user did not click a slot
        if (Objects.isNull(e.getClickedInventory())) {
            return;
        }

        if (e.getClickedInventory().getType() != InventoryType.PLAYER) {
            if (e.getWhoClicked() instanceof Player player) {
                // Crafting Table
                if (e.getSlot() == 0) {
                    e.setCancelled(true);
                    player.closeInventory();
                    MenuType.CRAFTING.builder()
                            .checkReachable(false)
                            .build(player)
                            .open();
                } else if (e.getSlot() == 1) {
                    // Fletching Table
                    e.setCancelled(true);
                    player.closeInventory();
                    GuiFletchingTable gui = new GuiFletchingTable(player);
                    gui.openGui();
                } else if (e.getSlot() == 2) {
                    // Smithing Table
                    e.setCancelled(true);
                    player.closeInventory();
                    MenuType.SMITHING.builder()
                            .checkReachable(false)
                            .build(player)
                            .open();
                } else if (e.getSlot() == 3) {
                    // Cartography Table
                    e.setCancelled(true);
                    player.closeInventory();
                    MenuType.CARTOGRAPHY_TABLE.builder()
                            .checkReachable(false)
                            .build(player)
                            .open();
                } else if (e.getSlot() == 4) {
                    // Loom
                    e.setCancelled(true);
                    player.closeInventory();
                    MenuType.LOOM.builder()
                            .checkReachable(false)
                            .build(player)
                            .open();
                } else if (e.getSlot() == 5) {
                    // Anvil
                    e.setCancelled(true);
                    player.closeInventory();
                    MenuType.ANVIL.builder()
                            .checkReachable(false)
                            .build(player)
                            .open();
                } else if (e.getSlot() == 6) {
                    // Grindstone
                    e.setCancelled(true);
                    player.closeInventory();
                    MenuType.GRINDSTONE.builder()
                            .checkReachable(false)
                            .build(player)
                            .open();
                } else if (e.getSlot() == 7) {
                    // Stonecutter
                    e.setCancelled(true);
                    player.closeInventory();
                    MenuType.STONECUTTER.builder()
                            .checkReachable(false)
                            .build(player)
                            .open();
                } else if (e.getSlot() == 8) {
                    // Sawmill
                    e.setCancelled(true);
                    player.closeInventory();
                    MenuType.STONECUTTER.builder()
                            .title(Component.text(Lang.getFor(player, "gui.recipes.station_sawmill")))
                            .checkReachable(false)
                            .build(player)
                            .open();
                }
            }
        }
    }
}
