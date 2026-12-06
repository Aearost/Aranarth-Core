package com.aearost.aranarthcore.event.player;

import com.aearost.aranarthcore.gui.GuiDefenderManage;
import com.aearost.aranarthcore.objects.DefenderMode;
import com.aearost.aranarthcore.objects.DefenderType;
import com.aearost.aranarthcore.objects.Dominion;
import com.aearost.aranarthcore.objects.DominionPermission;
import com.aearost.aranarthcore.objects.Outpost;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.DefenderUtils;
import com.aearost.aranarthcore.utils.DominionUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.aearost.aranarthcore.utils.OutpostUtils;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Handles click events for the per-defender management GUI.
 */
public class GuiDefenderManageClick {

    public void execute(InventoryClickEvent e) {
        e.setCancelled(true);

        if (Objects.isNull(e.getClickedInventory()) || e.getClickedInventory().getType() != InventoryType.CHEST) {
            return;
        }

        Player player = (Player) e.getWhoClicked();

        UUID defenderUUID = GuiDefenderManage.getDefenderForPlayer(player.getUniqueId());
        if (Objects.isNull(defenderUUID)) {
            return;
        }

        UUID dominionId = DefenderUtils.getDefenderDominionId(defenderUUID);
        if (Objects.isNull(dominionId)) {
            return;
        }

        Dominion dominion = DominionUtils.getDominionById(dominionId);
        if (Objects.isNull(dominion)) {
            return;
        }

        // Permission check
        boolean canManage = dominion.getLeader().equals(player.getUniqueId())
                || (Objects.nonNull(dominion.getMemberRank(player.getUniqueId()))
                && dominion.getDominionPermissions().hasPermission(
                dominion.getMemberRank(player.getUniqueId()), DominionPermission.MANAGE_DEFENDERS));
        if (!canManage) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.no_permission_defenders")));
            player.closeInventory();
            return;
        }

        ItemStack clicked = e.getCurrentItem();
        if (Objects.isNull(clicked) || clicked.getType() == Material.AIR) {
            return;
        }

        int slot = e.getSlot();

        if (slot == GuiDefenderManage.SLOT_MODE) {
            if (DefenderUtils.isFollowLockedFor(defenderUUID, player.getUniqueId(), dominion.getLeader())) {
                UUID followId = DefenderUtils.getFollowPlayerId(defenderUUID);
                String followerName = Objects.nonNull(followId)
                        ? (Objects.nonNull(Bukkit.getOfflinePlayer(followId).getName())
                        ? Bukkit.getOfflinePlayer(followId).getName() : Lang.getFor(player, "defender.another_player"))
                        : Lang.getFor(player, "defender.another_player");
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "defender.following", "player", followerName)));
                return;
            }

            DefenderMode currentMode = DefenderUtils.getDefenderMode(defenderUUID);
            DefenderMode nextMode = currentMode.next();

            // Resolve follow player and guard position for the incoming mode
            UUID followPlayerId = null;
            Location guardPosition = null;

            if (nextMode == DefenderMode.FOLLOW) {
                followPlayerId = player.getUniqueId();
            } else if (nextMode == DefenderMode.GUARD) {
                Entity entity = Bukkit.getEntity(defenderUUID);
                if (Objects.nonNull(entity)) {
                    guardPosition = entity.getLocation();
                } else {
                    // Entity is not loaded, fall back to dominion home
                    guardPosition = dominion.getDominionHome();
                }
            }

            DefenderUtils.setDefenderMode(defenderUUID, nextMode, followPlayerId, guardPosition);

            String modeKey = switch (nextMode) {
                case PATROL -> "defender.mode_patrol";
                case FOLLOW -> "defender.mode_follow";
                case IDLE -> "defender.mode_idle";
                case GUARD -> "defender.mode_guard";
            };
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, modeKey)));
            player.playSound(player, Sound.UI_BUTTON_CLICK, 0.5F, 1F);
            DefenderType type = DefenderUtils.getDefenderType(defenderUUID);
            boolean nowFollowLocked = DefenderUtils.isFollowLockedFor(defenderUUID, player.getUniqueId(), dominion.getLeader());
            Inventory inv = player.getOpenInventory().getTopInventory();
            inv.setItem(GuiDefenderManage.SLOT_MODE, nowFollowLocked
                    ? GuiDefenderManage.buildLockedModeButton(player, defenderUUID)
                    : GuiDefenderManage.buildModeButton(player, nextMode, defenderUUID));
            inv.setItem(13, GuiDefenderManage.buildInfoItem(player, type, defenderUUID, dominion, nextMode));
        } else if (slot == GuiDefenderManage.SLOT_TELEPORT_HOME) {
            Entity defender = Bukkit.getEntity(defenderUUID);
            if (Objects.isNull(defender)) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "defender.no_longer_available")));
                GuiDefenderManage.clearSession(player.getUniqueId());
                player.closeInventory();
                return;
            }
            Location homeLocation = DefenderUtils.getDefenderHomeLocation(defenderUUID);
            if (Objects.isNull(homeLocation)) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "defender.no_home_set")));
                return;
            }
            UUID assignedOutpostId = DefenderUtils.getAssignedOutpostId(defenderUUID);
            String homeName;
            if (Objects.nonNull(assignedOutpostId)) {
                Outpost outpost = OutpostUtils.getOutpostById(assignedOutpostId);
                homeName = Objects.nonNull(outpost) ? outpost.getName() : dominion.getName();
            } else {
                homeName = dominion.getName();
            }
            defender.teleport(homeLocation);
            DefenderUtils.setDefenderMode(defenderUUID, DefenderMode.PATROL, null, null);
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "defender.teleported_home", "name", homeName)));
            int tpVol = AranarthUtils.getPlayer(player.getUniqueId()).getTeleportSoundVolume();
            if (tpVol > 0) {
                player.playSound(player, Sound.ENTITY_ENDERMAN_TELEPORT, 0.5F * (tpVol / 100f), 1F);
            }
            GuiDefenderManage.clearSession(player.getUniqueId());
            player.closeInventory();
        } else if (slot == GuiDefenderManage.SLOT_LOCATION) {
            List<Outpost> outposts = OutpostUtils.getDominionOutposts(dominionId);
            if (outposts.isEmpty()) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "defender.no_outposts")));
                return;
            }
            UUID currentOutpostId = DefenderUtils.getAssignedOutpostId(defenderUUID);
            UUID nextOutpostId = null;
            if (Objects.isNull(currentOutpostId)) {
                nextOutpostId = outposts.get(0).getId();
            } else {
                int currentIndex = -1;
                for (int i = 0; i < outposts.size(); i++) {
                    if (outposts.get(i).getId().equals(currentOutpostId)) {
                        currentIndex = i;
                        break;
                    }
                }
                if (currentIndex == -1 || currentIndex == outposts.size() - 1) {
                    nextOutpostId = null; // cycle back to dominion
                } else {
                    nextOutpostId = outposts.get(currentIndex + 1).getId();
                }
            }
            DefenderUtils.setAssignedOutpost(defenderUUID, nextOutpostId);
            String assignMsg = Objects.isNull(nextOutpostId)
                    ? Lang.getFor(player, "defender.assigned_main", "name", dominion.getName())
                    : Lang.getFor(player, "defender.assigned_outpost", "name", OutpostUtils.getOutpostById(nextOutpostId).getName());
            player.sendMessage(ChatUtils.chatMessage(assignMsg));
            player.playSound(player, Sound.UI_BUTTON_CLICK, 0.5F, 1F);
            player.getOpenInventory().getTopInventory().setItem(GuiDefenderManage.SLOT_LOCATION,
                    GuiDefenderManage.buildLocationButton(player, defenderUUID, dominion));
        } else if (slot == GuiDefenderManage.SLOT_SELL) {
            DefenderType type = DefenderUtils.getDefenderType(defenderUUID);
            String result = DefenderUtils.sellDefender(player, dominion, type, defenderUUID);
            player.sendMessage(ChatUtils.chatMessage(result));
            player.playSound(player, Sound.ENTITY_ITEM_PICKUP, 0.5F, 1F);
            GuiDefenderManage.clearSession(player.getUniqueId());
            player.closeInventory();
        }
    }
}
