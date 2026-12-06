package com.aearost.aranarthcore.event.player;

import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.objects.Home;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;

import java.util.List;
import java.util.Objects;

/**
 * Handles the teleport logic for warps.
 */
public class GuiWarpClick {

    public void execute(InventoryClickEvent e) {
        // If the user did not click a slot
        if (Objects.isNull(e.getClickedInventory())) {
            return;
        }

        List<Home> warps = AranarthUtils.getWarps();

        if (e.getWhoClicked() instanceof Player player) {
            // Ensures the player is actually clicking a warp
            if (e.getSlot() >= warps.size()) {
                return;
            }

            if (e.getClickedInventory().getType() == InventoryType.CHEST) {
                // The icon must never be picked up, even if the teleport is cancelled
                e.setCancelled(true);
                AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
                for (int i = 0; i < warps.size(); i++) {
                    if (e.getSlot() == i) {
                        Home warp = warps.get(i);

                        if (player.hasPermission("aranarth.warp.modify")) {
                            Material heldItem = e.getCursor().getType();
                            // If the user is trying to update the icon of a warp

                            if (heldItem != Material.AIR) {
                                e.setCancelled(true);
                                if (heldItem == warp.getIcon()) {
                                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "warp.icon_same")));
                                } else {
                                    AranarthUtils.updateWarp(warp.getName(), warp.getLocation(), heldItem);
                                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "warp.icon_set", "name", warp.getName(), "icon",
                                            ChatUtils.getFormattedItemName(heldItem.name()))));
                                }
                                player.closeInventory();
                                return;
                            }
                        }

                        AranarthUtils.teleportPlayer(player, player.getLocation(), warp.getLocation(), aranarthPlayer.isInAdminMode(), warp.getName(),
                                Lang.getFor(player, "warp.teleported", "name", warp.getName()), success -> {
                                    if (success) {
                                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "warp.teleported", "name", warp.getName())));
                                    } else {
                                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "warp.teleport_failed", "name", warp.getName())));
                                    }
                                });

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
