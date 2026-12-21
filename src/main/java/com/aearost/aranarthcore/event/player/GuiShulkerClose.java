package com.aearost.aranarthcore.event.player;

import com.aearost.aranarthcore.gui.GuiHolder;
import com.aearost.aranarthcore.gui.GuiShulker;
import com.aearost.aranarthcore.utils.ShulkerUtils;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.Objects;

/**
 * Handles updating the shulker inventory when the GUI is closed.
 */
public class GuiShulkerClose {

    /**
     * Writes the GUI's contents back into the opened shulker box when the GUI is closed.
     *
     * @param e The event.
     */
    public void execute(InventoryCloseEvent e) {
        Inventory inventory = e.getInventory();
        HumanEntity entity = e.getPlayer();
        GuiHolder holder = GuiHolder.of(inventory);
        if (Objects.isNull(holder) || !(holder.getData() instanceof GuiShulker.OpenedShulker(int slot, ItemStack original))) {
            return;
        }
        // The contents were already saved when the player died, and the GUI closes after the drops were made
        if (entity.isDead()) {
            return;
        }

        ItemStack updated = ShulkerUtils.saveHeldShulker(entity, inventory, slot, original);
        if (Objects.nonNull(updated) && entity instanceof Player player) {
            Location locationBelow = player.getLocation().getBlock().getRelative(BlockFace.DOWN).getLocation();
            player.playSound(locationBelow, Sound.BLOCK_SHULKER_BOX_CLOSE, 1F, 1F);
        }
    }
}
