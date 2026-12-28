package com.aearost.aranarthcore.event.player;

import com.aearost.aranarthcore.gui.GuiRandomizer;
import com.aearost.aranarthcore.gui.GuiRandomizerPreview;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;

import java.util.Objects;

/**
 * Handles clicks in the Randomizer Preview GUI.
 */
public class GuiRandomizerPreviewClick {

    /**
     * Blocks taking the preview items and returns to the /randomizer GUI when the back button is clicked.
     *
     * @param e The event.
     */
    public void execute(InventoryClickEvent e) {
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (Objects.isNull(e.getClickedInventory()) || e.getClickedInventory().getType() == InventoryType.PLAYER) {
            return;
        }
        if (e.getSlot() != GuiRandomizerPreview.BACK_SLOT) {
            return;
        }

        player.playSound(player, Sound.UI_BUTTON_CLICK, 1F, 0.8F);
        if (!player.hasPermission("aranarth.randomizer")) {
            player.closeInventory();
            return;
        }

        new GuiRandomizer(player).openGui();
    }
}
