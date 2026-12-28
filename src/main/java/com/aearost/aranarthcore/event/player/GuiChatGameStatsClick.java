package com.aearost.aranarthcore.event.player;

import com.aearost.aranarthcore.gui.GuiChatGameStats;
import com.aearost.aranarthcore.gui.GuiTopGuesses;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;

import java.util.Objects;

/**
 * Handles clicks in the Chat Game Stats GUI: going back to the Top Guesses board or closing it.
 */
public class GuiChatGameStatsClick {

    /**
     * Handles a click in the Chat Game Stats GUI.
     *
     * @param e The event.
     */
    public void execute(InventoryClickEvent e) {
        if (Objects.isNull(e.getClickedInventory()) || !(e.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (e.getClickedInventory().getType() != InventoryType.CHEST) {
            return;
        }

        e.setCancelled(true);
        if (e.getSlot() == GuiChatGameStats.BACK_SLOT) {
            player.playSound(player, Sound.UI_BUTTON_CLICK, 0.25F, 1);
            // Returns to the page and game the player was looking at, or the first page of every game
            GuiTopGuesses.BoardView boardView = GuiTopGuesses.getBoardView(player.getUniqueId());
            if (Objects.isNull(boardView)) {
                GuiTopGuesses.open(player, 0, null);
                return;
            }
            GuiTopGuesses.open(player, boardView.pageNum(), boardView.filter());
        } else if (e.getSlot() == GuiChatGameStats.EXIT_SLOT) {
            player.playSound(player, Sound.UI_BUTTON_CLICK, 0.25F, 1);
            player.closeInventory();
        }
    }
}
