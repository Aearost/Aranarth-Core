package com.aearost.aranarthcore.event.player;

import com.aearost.aranarthcore.gui.GuiDominionMembers;
import com.aearost.aranarthcore.gui.GuiDominionPermissions;
import com.aearost.aranarthcore.objects.Dominion;
import com.aearost.aranarthcore.objects.DominionRank;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.DominionUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.destroystokyo.paper.profile.PlayerProfile;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.Objects;
import java.util.UUID;

/**
 * Handles click events for the Dominion Members GUI.
 * Clicking a skull cycles that member's rank: NEWCOMER - CITIZEN - LIEUTENANT - NEWCOMER.
 * The leader's skull cannot be cycled here.
 */
public class GuiDominionMembersClick {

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

        // Only the leader can change ranks
        if (!dominion.getLeader().equals(player.getUniqueId())) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.leader_only_ranks")));
            return;
        }

        ItemStack clicked = e.getCurrentItem();
        if (Objects.isNull(clicked) || !clicked.hasItemMeta()) {
            return;
        }

        // Back button navigates to the main permissions screen
        if (clicked.getType() == Material.BARRIER) {
            new GuiDominionPermissions(player).openGui();
            player.playSound(player, Sound.UI_BUTTON_CLICK, 0.5F, 1F);
            return;
        }

        if (!(clicked.getItemMeta() instanceof SkullMeta skullMeta)) {
            return;
        }

        PlayerProfile skullProfile = skullMeta.getPlayerProfile();
        if (Objects.isNull(skullProfile) || Objects.isNull(skullProfile.getId())) {
            return;
        }

        UUID targetUuid = skullProfile.getId();

        // Cannot change the leader's rank through this GUI
        if (targetUuid.equals(dominion.getLeader())) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.use_setleader")));
            return;
        }

        // Cannot change your own rank (leader changing themselves doesn't make sense)
        if (targetUuid.equals(player.getUniqueId())) {
            return;
        }

        DominionRank currentRank = dominion.getMemberRank(targetUuid);
        if (Objects.isNull(currentRank) || currentRank == DominionRank.LEADER) {
            return;
        }

        DominionRank nextRank = cycleRank(currentRank);
        dominion.setMemberRank(targetUuid, nextRank);
        DominionUtils.updateDominion(dominion);
        String rankName = DominionUtils.getFormattedRankName(player, nextRank);

        String nickname = AranarthUtils.getNickname(Bukkit.getOfflinePlayer(targetUuid));
        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.rank_set", "player", nickname, "rank", rankName)));
        player.playSound(player, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.5F, 1F);

        // Notify the member if they're online
        Player targetPlayer = Bukkit.getPlayer(targetUuid);
        if (Objects.nonNull(targetPlayer) && targetPlayer.isOnline()) {
            targetPlayer.sendMessage(
                    ChatUtils.chatMessage(Lang.getFor(targetPlayer, "dominion.your_rank_changed", "name", dominion.getName(), "rank", rankName)));
        }

        // Refresh the GUI
        GuiDominionMembers.open(player);
    }

    /**
     * Cycles a rank upward, wrapping around from LIEUTENANT back to NEWCOMER.
     * LEADER is not included in the cycle.
     */
    private DominionRank cycleRank(DominionRank rank) {
        return switch (rank) {
            case ENEMIED -> DominionRank.ENEMIED;
            case WANDERER -> DominionRank.WANDERER;
            case NEUTRAL -> DominionRank.NEUTRAL;
            case TRUCED -> DominionRank.TRUCED;
            case ALLIED -> DominionRank.ALLIED;
            case NEWCOMER -> DominionRank.CITIZEN;
            case CITIZEN -> DominionRank.LIEUTENANT;
            case LIEUTENANT -> DominionRank.NEWCOMER;
            case LEADER -> DominionRank.LEADER;
        };
    }
}
