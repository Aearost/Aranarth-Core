package com.aearost.aranarthcore.event.player;

import com.aearost.aranarthcore.enums.ChatGameType;
import com.aearost.aranarthcore.gui.GuiChatGameStats;
import com.aearost.aranarthcore.gui.GuiTopGuesses;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;

import java.util.Objects;

/**
 * Handles clicks in the Top Guesses GUI: changing page, ranking by a game and opening a player's stats.
 */
public class GuiTopGuessesClick {

    /**
     * Handles a click in the Top Guesses GUI.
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
        GuiTopGuesses.BoardView boardView = GuiTopGuesses.getBoardView(player.getUniqueId());
        if (Objects.isNull(boardView)) {
            return;
        }
        int currentPage = boardView.pageNum();
        int pageCount = boardView.getPageCount();
        int slot = e.getSlot();

        if (slot < GuiTopGuesses.PAGE_SIZE) {
            int index = currentPage * GuiTopGuesses.PAGE_SIZE + slot;
            if (index < boardView.sortedUuids().size()) {
                playClick(player);
                GuiChatGameStats.open(player, boardView.sortedUuids().get(index));
            }
            return;
        }

        if (slot == GuiTopGuesses.PREVIOUS_SLOT) {
            if (pageCount > 1) {
                playClick(player);
                GuiTopGuesses.open(player, currentPage > 0 ? currentPage - 1 : pageCount - 1, boardView.filter());
            }
        } else if (slot == GuiTopGuesses.NEXT_SLOT) {
            if (pageCount > 1) {
                playClick(player);
                GuiTopGuesses.open(player, currentPage + 1 < pageCount ? currentPage + 1 : 0, boardView.filter());
            }
        } else if (slot == GuiTopGuesses.EXIT_SLOT) {
            playClick(player);
            player.closeInventory();
        } else if (slot == GuiTopGuesses.ALL_GAMES_SLOT) {
            selectFilter(player, boardView, null);
        } else {
            for (ChatGameType type : ChatGameType.values()) {
                if (GuiTopGuesses.getGameSlot(type) == slot) {
                    selectFilter(player, boardView, type);
                    return;
                }
            }
        }
    }

    private void selectFilter(Player player, GuiTopGuesses.BoardView boardView, ChatGameType filter) {
        if (boardView.filter() == filter) {
            return;
        }
        playClick(player);
        GuiTopGuesses.open(player, 0, filter);
    }

    private void playClick(Player player) {
        player.playSound(player, Sound.UI_BUTTON_CLICK, 0.25F, 1);
    }
}
