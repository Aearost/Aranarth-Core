package com.aearost.aranarthcore.event.player;

import com.aearost.aranarthcore.enums.RankBoost;
import com.aearost.aranarthcore.gui.GuiRankBoost;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.RankBoostUtils;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;

import java.util.Objects;

/**
 * Handles turning rank boosts on and off when a player clicks in the rank boosts GUI.
 */
public class GuiRankBoostClick {

    /**
     * Handles a click in the rank boosts GUI.
     *
     * @param e The event.
     */
    public void execute(InventoryClickEvent e) {
        e.setCancelled(true);
        if (Objects.isNull(e.getClickedInventory()) || e.getClickedInventory().getType() == InventoryType.PLAYER) {
            return;
        }

        Player player = (Player) e.getWhoClicked();
        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
        int slot = e.getSlot();
        switch (slot) {
            case GuiRankBoost.SLOT_EXIT -> {
                player.closeInventory();
                player.playSound(player, Sound.UI_BUTTON_CLICK, 1F, 0.8F);
                return;
            }
            case GuiRankBoost.SLOT_ENABLE_ALL, GuiRankBoost.SLOT_DISABLE_ALL -> {
                RankBoostUtils.setAllDisabled(aranarthPlayer, slot == GuiRankBoost.SLOT_DISABLE_ALL);
                player.playSound(player, Sound.ENTITY_CHICKEN_EGG, 0.5F, 1.75F);
            }
            default -> {
                RankBoost boost = GuiRankBoost.getBoostAt(slot);
                if (Objects.isNull(boost)) {
                    return;
                }
                aranarthPlayer.setRankBoostDisabled(boost, !aranarthPlayer.isRankBoostDisabled(boost));
                player.playSound(player, Sound.UI_BUTTON_CLICK, 1F, 0.8F);
            }
        }

        AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
        GuiRankBoost.populateBoosts(player, e.getView().getTopInventory());
    }
}
