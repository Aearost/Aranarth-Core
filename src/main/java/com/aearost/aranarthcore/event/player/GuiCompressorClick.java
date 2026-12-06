package com.aearost.aranarthcore.event.player;

import com.aearost.aranarthcore.gui.GuiCompressor;
import com.aearost.aranarthcore.utils.AranarthUtils;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;

import java.util.Objects;

/**
 * Handles the page changing logic of the server store.
 */
public class GuiCompressorClick {

    public void execute(InventoryClickEvent e) {
        e.setCancelled(true);

        if (Objects.isNull(e.getClickedInventory())) {
            return;
        }

        if (e.getClickedInventory().getType() == InventoryType.PLAYER) {
            return;
        }

        Player player = (Player) e.getWhoClicked();

        int slot = e.getSlot();
        if (slot < 9 || slot >= 38) {
            // Toggle compressor
            if (slot == 4) {
                player.closeInventory();
                player.playSound(player, Sound.UI_BUTTON_CLICK, 1F, 0.8F);
                AranarthUtils.toggleCompressor(player);
            } else if (slot == 49) {
                // Exit
                player.closeInventory();
                player.playSound(player, Sound.UI_BUTTON_CLICK, 1F, 0.8F);
            } else if (slot == 45) {
                // Enable All
                AranarthUtils.compressAllMaterials(player.getUniqueId());
                player.playSound(player, Sound.ENTITY_CHICKEN_EGG, 0.5F, 1.75F);
                GuiCompressor.populate(player.getOpenInventory().getTopInventory(), player);
            } else if (slot == 53) {
                // Disable All
                AranarthUtils.stopCompressingAllMaterials(player.getUniqueId());
                player.playSound(player, Sound.ENTITY_CHICKEN_EGG, 0.5F, 1.75F);
                GuiCompressor.populate(player.getOpenInventory().getTopInventory(), player);
            }
            return;
        }

        if (!AranarthUtils.isCompressible(e.getClickedInventory().getItem(slot), false)) {
            return;
        }

        Material material = e.getClickedInventory().getItem(slot).getType();
        boolean isCompressing = AranarthUtils.isItemBeingCompressed(player.getUniqueId(), material);

        // Make it no longer be compressible
        if (isCompressing) {
            AranarthUtils.removeCompressibleItem(player.getUniqueId(), material);
        } else {
            // Make it compressible
            AranarthUtils.addCompressibleItem(player.getUniqueId(), material);
        }
        player.playSound(player, Sound.UI_BUTTON_CLICK, 1F, 0.8F);
        GuiCompressor.populate(player.getOpenInventory().getTopInventory(), player);
    }
}
