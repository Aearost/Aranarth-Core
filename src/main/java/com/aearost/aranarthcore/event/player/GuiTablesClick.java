package com.aearost.aranarthcore.event.player;

import com.aearost.aranarthcore.gui.GuiFletchingTable;
import com.aearost.aranarthcore.utils.Lang;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.MenuType;

import java.util.Objects;

/**
 * Handles opening the chosen table from the Tables GUI.
 */
public class GuiTablesClick {

    /**
     * Opens the table matching the clicked item, so the GUI's slot order can change freely.
     *
     * @param e The event.
     */
    public void execute(InventoryClickEvent e) {
        if (Objects.isNull(e.getClickedInventory()) || e.getClickedInventory().getType() == InventoryType.PLAYER) {
            return;
        }
        if (!(e.getWhoClicked() instanceof Player player)) {
            return;
        }

        e.setCancelled(true);
        ItemStack clicked = e.getCurrentItem();
        if (Objects.isNull(clicked)) {
            return;
        }

        switch (clicked.getType()) {
            case CRAFTING_TABLE -> {
                player.closeInventory();
                MenuType.CRAFTING.builder().checkReachable(false).build(player).open();
            }
            case STONECUTTER -> {
                player.closeInventory();
                MenuType.STONECUTTER.builder().checkReachable(false).build(player).open();
            }
            case OAK_LOG -> {
                player.closeInventory();
                MenuType.STONECUTTER.builder()
                        .title(Component.text(Lang.getFor(player, "gui.recipes.station_sawmill")))
                        .checkReachable(false)
                        .build(player)
                        .open();
            }
            case ANVIL -> {
                player.closeInventory();
                MenuType.ANVIL.builder().checkReachable(false).build(player).open();
            }
            case GRINDSTONE -> {
                player.closeInventory();
                MenuType.GRINDSTONE.builder().checkReachable(false).build(player).open();
            }
            case SMITHING_TABLE -> {
                player.closeInventory();
                MenuType.SMITHING.builder().checkReachable(false).build(player).open();
            }
            case FLETCHING_TABLE -> {
                player.closeInventory();
                new GuiFletchingTable(player).openGui();
            }
            case CARTOGRAPHY_TABLE -> {
                player.closeInventory();
                MenuType.CARTOGRAPHY_TABLE.builder().checkReachable(false).build(player).open();
            }
            case LOOM -> {
                player.closeInventory();
                MenuType.LOOM.builder().checkReachable(false).build(player).open();
            }
            default -> {
                // Not a table item
            }
        }
    }
}
