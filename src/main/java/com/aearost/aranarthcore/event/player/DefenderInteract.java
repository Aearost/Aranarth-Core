package com.aearost.aranarthcore.event.player;

import com.aearost.aranarthcore.gui.GuiDefenderManage;
import com.aearost.aranarthcore.objects.Dominion;
import com.aearost.aranarthcore.objects.DominionPermission;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.DefenderUtils;
import com.aearost.aranarthcore.utils.DominionUtils;
import com.aearost.aranarthcore.utils.Lang;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerInteractEntityEvent;

import java.util.Objects;
import java.util.UUID;

/**
 * Opens the defender management GUI when a player right-clicks one of their dominion's defenders.
 */
public class DefenderInteract {

    public void execute(PlayerInteractEntityEvent e) {
        UUID entityUUID = e.getRightClicked().getUniqueId();
        if (!DefenderUtils.isDefender(entityUUID)) {
            return;
        }

        e.setCancelled(true);

        Player player = e.getPlayer();
        UUID dominionId = DefenderUtils.getDefenderDominionId(entityUUID);
        Dominion dominion = DominionUtils.getDominionById(dominionId);
        if (Objects.isNull(dominion)) {
            return;
        }

        boolean canManage = dominion.getLeader().equals(player.getUniqueId())
                || (Objects.nonNull(dominion.getMemberRank(player.getUniqueId()))
                && dominion.getDominionPermissions().hasPermission(
                dominion.getMemberRank(player.getUniqueId()), DominionPermission.MANAGE_DEFENDERS));
        if (!canManage) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.no_permission_defenders")));
            return;
        }

        GuiDefenderManage.open(player, entityUUID);
    }
}
