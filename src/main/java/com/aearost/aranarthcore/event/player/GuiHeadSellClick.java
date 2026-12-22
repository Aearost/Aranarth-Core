package com.aearost.aranarthcore.event.player;

import com.aearost.aranarthcore.gui.GuiHeadExchange;
import com.aearost.aranarthcore.gui.GuiHeadSell;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.aearost.aranarthcore.utils.MobHeadUtils;
import org.bukkit.Sound;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;

import java.util.Objects;

/**
 * Handles selling mob heads when a player clicks in the Sell Heads GUI.
 */
public class GuiHeadSellClick {

    /**
     * Handles a click in the Sell Heads GUI.
     *
     * @param e The event.
     */
    public void execute(InventoryClickEvent e) {
        e.setCancelled(true);
        Inventory gui = e.getView().getTopInventory();
        if (e.getClickedInventory() != gui || !(e.getWhoClicked() instanceof Player player)) {
            return;
        }

        // A double-click arrives after both of its single clicks, so it would sell a third head
        if (e.getClick() == ClickType.DOUBLE_CLICK) {
            return;
        }

        int slot = e.getSlot();
        switch (slot) {
            case GuiHeadSell.SLOT_BACK -> {
                player.playSound(player, Sound.UI_BUTTON_CLICK, 0.25F, 1);
                new GuiHeadExchange(player).openGui();
            }
            case GuiHeadSell.SLOT_EXIT -> {
                player.closeInventory();
                player.playSound(player, Sound.UI_BUTTON_CLICK, 0.25F, 1);
            }
            case GuiHeadSell.SLOT_SELL_ALL -> sell(player, gui, null, Integer.MAX_VALUE);
            default -> {
                EntityType type = GuiHeadSell.getTypeAt(gui, slot);
                if (Objects.nonNull(type)) {
                    sell(player, gui, type, e.isShiftClick() ? Integer.MAX_VALUE : 1);
                }
            }
        }
    }

    private void sell(Player player, Inventory gui, EntityType type, int limit) {
        // The player can be moved to another world while the GUI is open
        if (!AranarthUtils.isSurvivalWorld(player.getWorld().getName())) {
            player.closeInventory();
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.survival_only")));
            return;
        }

        if (MobHeadUtils.sellHeads(player, type, limit)) {
            AranarthUtils.playPingSound(player);
        }
        GuiHeadSell.populateHeads(player, gui);
    }
}
