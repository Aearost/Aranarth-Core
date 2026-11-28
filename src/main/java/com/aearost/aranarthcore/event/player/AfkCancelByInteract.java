package com.aearost.aranarthcore.event.player;

import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.utils.AranarthUtils;
import org.bukkit.entity.Player;

import java.util.Objects;

/**
 * Handles canceling a player's AFK status, or resetting their AFK timer, when they perform any real activity.
 */
public class AfkCancelByInteract {

    public void execute(Player player) {
        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
        if (Objects.isNull(aranarthPlayer) || Objects.isNull(aranarthPlayer.getAfkLocation())) {
            return;
        }

        if (AranarthUtils.isAfk(aranarthPlayer)) {
            AranarthUtils.toggleAfkStatus(player.getUniqueId(), false);
        } else {
            // Reset their AFK timer so activity without changing blocks still counts
            aranarthPlayer.setAfkLocation(null);
            AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
        }
    }
}
