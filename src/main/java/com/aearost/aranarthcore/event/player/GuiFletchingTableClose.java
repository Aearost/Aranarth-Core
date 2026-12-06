package com.aearost.aranarthcore.event.player;

import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.ItemStack;

import java.util.Objects;

/**
 * Puts items in the player's inventory if they were in the Fletching Table GUI.
 */
public class GuiFletchingTableClose {

    public void execute(InventoryCloseEvent e) {
        ItemStack[] contents = e.getInventory().getContents();
        Player player = (Player) e.getPlayer();
        if (Objects.nonNull(contents[2])) {
            player.getInventory().addItem(contents[2]);
        }
        if (Objects.nonNull(contents[5])) {
            player.getInventory().addItem(contents[5]);
        }
        if (Objects.nonNull(contents[8])) {
            player.getInventory().addItem(contents[8]);
        }
    }
}
