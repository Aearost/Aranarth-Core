package com.aearost.aranarthcore.event.player;

import com.aearost.aranarthcore.gui.GuiMcstats;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;

import java.util.Objects;

/**
 * Handles clicks in the /mcstats GUI.
 */
public class GuiMcstatsClick {

    public void execute(InventoryClickEvent e) {
        if (Objects.isNull(e.getClickedInventory())) {
            return;
        }

        if (e.getWhoClicked() instanceof Player player) {
            String title = ChatUtils.stripColorFormatting(e.getView().getTitle());
            if (!title.equals(Lang.getFor(player, GuiMcstats.TITLE_SELF_KEY)) && !title.endsWith(Lang.getFor(player, GuiMcstats.TITLE_SUFFIX_KEY))) {
                return;
            }

            if (e.getClickedInventory().getType() == InventoryType.CHEST) {
                e.setCancelled(true);
                if (e.getSlot() == 49) {
                    player.closeInventory();
                    player.playSound(player, Sound.UI_BUTTON_CLICK, 0.25F, 1);
                }
            }
        }
    }
}
