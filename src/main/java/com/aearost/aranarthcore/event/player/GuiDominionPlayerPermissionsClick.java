package com.aearost.aranarthcore.event.player;

import com.aearost.aranarthcore.gui.GuiDominionPermissions;
import com.aearost.aranarthcore.gui.GuiDominionPlayerPermissions;
import com.aearost.aranarthcore.objects.Dominion;
import com.aearost.aranarthcore.objects.DominionPermission;
import com.aearost.aranarthcore.objects.DominionRank;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.DominionUtils;
import com.aearost.aranarthcore.utils.Lang;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.ItemStack;

import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Handles click events for the player-specific Dominion permission GUI.
 */
public class GuiDominionPlayerPermissionsClick {

    public void execute(InventoryClickEvent e) {
        e.setCancelled(true);

        if (Objects.isNull(e.getClickedInventory()) || e.getClickedInventory().getType() != InventoryType.CHEST) {
            return;
        }

        Player player = (Player) e.getWhoClicked();
        Dominion dominion = DominionUtils.getPlayerDominion(player.getUniqueId());
        if (Objects.isNull(dominion)) {
            return;
        }

        // Only the leader may use this GUI
        if (!dominion.getLeader().equals(player.getUniqueId())) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.leader_only_permissions")));
            return;
        }

        UUID targetUuid = GuiDominionPlayerPermissions.getTarget(player.getUniqueId());
        if (Objects.isNull(targetUuid)) {
            return;
        }

        ItemStack clicked = e.getCurrentItem();
        if (Objects.isNull(clicked) || !clicked.hasItemMeta() || !clicked.getItemMeta().hasDisplayName()) {
            return;
        }

        // Back button
        if (clicked.getType() == Material.BARRIER) {
            GuiDominionPlayerPermissions.clearTarget(player.getUniqueId());
            new GuiDominionPermissions(player).openGui();
            player.playSound(player, Sound.UI_BUTTON_CLICK, 0.5F, 1F);
            return;
        }

        // Restore Defaults
        if (e.getSlot() == 4 && clicked.getType() == Material.ENDER_PEARL) {
            dominion.clearPlayerPermissionOverrides(targetUuid);
            DominionUtils.updateDominion(dominion);
            // Update all permission slots in-place (no overrides remain, effective = inherited)
            boolean isMemberForRestore = dominion.getMembers().contains(targetUuid);
            boolean isRelationForRestore;
            DominionRank rankForRestore;
            if (isMemberForRestore) {
                rankForRestore = dominion.getMemberRank(targetUuid);
                if (Objects.isNull(rankForRestore)) {
                    rankForRestore = DominionRank.NEWCOMER;
                }
                isRelationForRestore = false;
            } else {
                Dominion targetDominion = DominionUtils.getPlayerDominion(targetUuid);
                rankForRestore = DominionUtils.getRelationKey(targetDominion, dominion);
                isRelationForRestore = true;
            }
            Set<DominionPermission> inheritedPermsForRestore = dominion.getDominionPermissions().getPermissions(rankForRestore);
            Map<Integer, DominionPermission> slotMapForRestore = isRelationForRestore
                    ? GuiDominionPermissions.getRelationSlotPermissions()
                    : GuiDominionPermissions.getRankSlotPermissions();
            for (Map.Entry<Integer, DominionPermission> entry : slotMapForRestore.entrySet()) {
                if (isRelationForRestore && entry.getValue() == DominionPermission.PVP
                        && (rankForRestore == DominionRank.NEUTRAL || rankForRestore == DominionRank.ENEMIED
                        || rankForRestore == DominionRank.WANDERER)) {
                    continue;
                }
                boolean eff = inheritedPermsForRestore.contains(entry.getValue());
                e.getClickedInventory().setItem(entry.getKey(),
                        GuiDominionPlayerPermissions.buildPlayerPermissionItem(player, entry.getValue(), eff, false));
            }
            player.updateInventory();
            player.playSound(player, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.5F, 1F);
            return;
        }

        // Determine which permission was clicked
        boolean isMember = dominion.getMembers().contains(targetUuid);
        DominionRank effectiveRank;
        boolean isRelation;

        if (isMember) {
            effectiveRank = dominion.getMemberRank(targetUuid);
            if (Objects.isNull(effectiveRank)) {
                effectiveRank = DominionRank.NEWCOMER;
            }
            isRelation = false;
        } else {
            Dominion targetDominion = DominionUtils.getPlayerDominion(targetUuid);
            effectiveRank = DominionUtils.getRelationKey(targetDominion, dominion);
            isRelation = true;
        }

        Map<Integer, DominionPermission> slotMap = isRelation
                ? GuiDominionPermissions.getRelationSlotPermissions()
                : GuiDominionPermissions.getRankSlotPermissions();

        DominionPermission perm = slotMap.get(e.getSlot());
        if (Objects.isNull(perm)) {
            return;
        }

        // PVP not toggleable for these relations
        if (isRelation && perm == DominionPermission.PVP
                && (effectiveRank == DominionRank.NEUTRAL
                || effectiveRank == DominionRank.ENEMIED
                || effectiveRank == DominionRank.WANDERER)) {
            return;
        }

        // Determine the inherited value for this permission
        Set<DominionPermission> inheritedPerms = dominion.getDominionPermissions().getPermissions(effectiveRank);
        boolean inheritedValue = inheritedPerms.contains(perm);

        dominion.togglePlayerPermissionOverride(targetUuid, perm, inheritedValue);
        DominionUtils.updateDominion(dominion);

        // Recompute effective value after the override toggle
        Map<DominionPermission, Boolean> overrides = dominion.getPlayerPermissionOverrides()
                .getOrDefault(targetUuid, Collections.emptyMap());
        boolean effective = overrides.containsKey(perm) ? overrides.get(perm) : inheritedValue;
        boolean isOverridden = overrides.containsKey(perm);
        e.getClickedInventory().setItem(e.getSlot(),
                GuiDominionPlayerPermissions.buildPlayerPermissionItem(player, perm, effective, isOverridden));
        player.updateInventory();
        player.playSound(player, Sound.BLOCK_NOTE_BLOCK_XYLOPHONE, 0.5F, 1.5F);
    }
}
