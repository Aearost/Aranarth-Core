package com.aearost.aranarthcore.event.player;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.gui.GuiDominionPermissions;
import com.aearost.aranarthcore.gui.GuiOutposts;
import com.aearost.aranarthcore.network.NetworkManager;
import com.aearost.aranarthcore.network.PendingTeleport;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.objects.Dominion;
import com.aearost.aranarthcore.objects.DominionPermission;
import com.aearost.aranarthcore.objects.Outpost;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.DominionUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.aearost.aranarthcore.utils.OutpostUtils;
import com.aearost.aranarthcore.utils.PersistenceUtils;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Objects;

/**
 * Handles click events for the Dominion Outposts GUI.
 */
public class GuiOutpostsClick {

    public void execute(InventoryClickEvent e) {
        if (Objects.isNull(e.getClickedInventory()) || e.getClickedInventory().getType() != InventoryType.CHEST) {
            return;
        }

        e.setCancelled(true);

        Player player = (Player) e.getWhoClicked();
        Dominion dominion = DominionUtils.getPlayerDominion(player.getUniqueId());
        if (Objects.isNull(dominion)) {
            return;
        }

        ItemStack clicked = e.getCurrentItem();
        if (Objects.isNull(clicked) || clicked.getType() == Material.AIR) {
            return;
        }

        // Back button
        if (clicked.getType() == Material.BARRIER) {
            new GuiDominionPermissions(player).openGui();
            player.playSound(player, Sound.UI_BUTTON_CLICK, 0.5F, 1F);
            return;
        }

        // Check if clicked an outpost slot
        int slot = e.getSlot();
        int[] outpostSlots = GuiOutposts.getOutpostSlots();
        int outpostIndex = -1;
        for (int i = 0; i < outpostSlots.length; i++) {
            if (outpostSlots[i] == slot) {
                outpostIndex = i + 1;
                break;
            }
        }

        if (outpostIndex == -1) {
            return;
        }

        // Locked slot
        if (clicked.getType() == Material.RED_CONCRETE) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.outpost_not_unlocked")));
            return;
        }

        if (!clicked.hasItemMeta() || !clicked.getItemMeta().hasDisplayName()) {
            return;
        }

        // Empty slot (outpost available but not yet created)
        String displayName = ChatUtils.stripColorFormatting(clicked.getItemMeta().getDisplayName());
        String emptySlotPrefix = ChatUtils.stripColorFormatting(Lang.getFor(player, "gui.outposts.empty", "n", "\u0000")).split("\u0000")[0];
        if (displayName.startsWith(emptySlotPrefix)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.outpost_how_to_create")));
            player.playSound(player, Sound.UI_BUTTON_CLICK, 0.5F, 1F);
            return;
        }

        // Active outpost, teleport to home
        int finalOutpostIndex = outpostIndex;
        List<Outpost> outposts = OutpostUtils.getDominionOutposts(dominion.getId());
        Outpost outpost = outposts.stream()
                .filter(o -> o.getOutpostIndex() == finalOutpostIndex)
                .findFirst().orElse(null);

        if (Objects.isNull(outpost)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.outpost_not_found", "name", displayName)));
            return;
        }

        // Drag an item onto the slot to change the outpost icon
        Material heldItem = Objects.nonNull(e.getCursor()) ? e.getCursor().getType() : Material.AIR;
        if (heldItem != Material.AIR) {
            if (!dominion.getLeader().equals(player.getUniqueId())
                    && !DominionUtils.hasPermission(player, dominion, DominionPermission.MANAGE_OUTPOSTS)) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.outpost_icon_no_permission")));
                player.closeInventory();
                return;
            }
            if (heldItem == outpost.getIcon()) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.outpost_icon_same")));
            } else {
                outpost.setIcon(heldItem);
                Bukkit.getScheduler().runTaskAsynchronously(AranarthCore.getInstance(), PersistenceUtils::saveOutposts);
                player.sendMessage(ChatUtils.chatMessage(
                        Lang.getFor(player, "outpost.icon_set", "name", ChatUtils.stripColorFormatting(outpost.getName()), "icon",
                                ChatUtils.getFormattedItemName(heldItem.name()))));
                if (NetworkManager.isActive()) {
                    NetworkManager.getInstance().publishOutpostUpdate(outpost);
                }
            }
            player.closeInventory();
            return;
        }

        AranarthPlayer clicker = AranarthUtils.getPlayer(player.getUniqueId());
        if (!clicker.isInAdminMode() && !dominion.getLeader().equals(player.getUniqueId())
                && !DominionUtils.hasPermission(player, dominion, DominionPermission.OUTPOST_HOME)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.outpost_no_permission_home")));
            player.closeInventory();
            return;
        }

        // If the outpost's dominion lives on a different server, transfer there and re-run the command
        if (NetworkManager.isActive()) {
            String currentServer = AranarthCore.getInstance().getConfig().getString("network.this-server", "survival");
            String worldName = dominion.getDominionHomeWorldName();
            String resolvedServer = null;
            if (Objects.nonNull(worldName)) {
                String smpServer = AranarthCore.getInstance().getConfig().getString("network.servers.smp", "smp");
                String survivalServer = AranarthCore.getInstance().getConfig().getString("network.servers.survival", "survival");
                if (worldName.startsWith("smp")) {
                    resolvedServer = smpServer;
                } else if (worldName.startsWith("world")) {
                    resolvedServer = survivalServer;
                }
            }
            String targetServer = resolvedServer;
            if (Objects.nonNull(targetServer) && !targetServer.equals(currentServer)) {
                AranarthPlayer ap = AranarthUtils.getPlayer(player.getUniqueId());
                String cmd = "dominion outpost home " + ChatUtils.stripColorFormatting(outpost.getName());
                player.closeInventory();
                AranarthUtils.teleportPlayer(player, player.getLocation(), player.getLocation(),
                        ap.isInAdminMode(), Lang.getFor(player, "teleport.title_dominion"), Lang.getFor(player, "teleport.transferring_outpost"), success -> {
                            if (success) {
                                NetworkManager.getInstance().saveInventoryAndTransfer(player, targetServer,
                                        PendingTeleport.forCommand(cmd, Lang.getFor(player, "teleport.title_dominion"),
                                                Lang.getFor(player, "teleport.to_outpost")));
                            }
                        });
                return;
            }
        }

        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
        AranarthUtils.teleportPlayer(player, player.getLocation(), outpost.getHome(), aranarthPlayer.isInAdminMode(), outpost.getName(),
                Lang.getFor(player, "outpost.teleported", "name", outpost.getName()), success -> {
                    if (success) {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "outpost.teleported", "name", outpost.getName())));
                    } else {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "outpost.teleport_failed", "name", outpost.getName())));
                    }
                });
        player.closeInventory();
    }
}
