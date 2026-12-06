package com.aearost.aranarthcore.event.player;

import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.objects.Home;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;

import java.util.Objects;

/**
 * Handles the deletion logic for homes.
 */
public class GuiDelhomeClick {

    public void execute(InventoryClickEvent e) {
        // If the user did not click a slot
        if (Objects.isNull(e.getClickedInventory())) {
            return;
        }

        e.setCancelled(true);

        if (e.getWhoClicked() instanceof Player player) {
            AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());

            // Ensures the player is actually clicking a home
            if (e.getSlot() >= aranarthPlayer.getHomes().size()) {
                return;
            }

            if (e.getClickedInventory().getType() == InventoryType.CHEST) {
                for (int i = 0; i < aranarthPlayer.getHomes().size(); i++) {
                    if (e.getSlot() == i) {
                        Home home = aranarthPlayer.getHomes().get(i);
                        AranarthUtils.deletePlayerHome(player, ChatUtils.stripColorFormatting(home.getName()));
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "home.deleted", "name", home.getName())));
                        player.closeInventory();
                        return;
                    }
                }
                player.closeInventory();
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.error")));
            }
        }
    }
}
