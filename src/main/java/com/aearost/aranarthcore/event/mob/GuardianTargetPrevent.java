package com.aearost.aranarthcore.event.mob;

import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.DefenderUtils;
import org.bukkit.entity.Guardian;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityTargetEvent;

/**
 * Deals with preventing Guardians and Elder Guardians from targeting players.
 */
public class GuardianTargetPrevent {

    public void execute(EntityTargetEvent e) {
        // Defender guardians follow dominion PvP rules (handled by DefenderTarget), not this aquatic exemption
        if (DefenderUtils.isDefender(e.getEntity().getUniqueId())) {
            return;
        }
        if (e.getEntity() instanceof Guardian guardian) {
            if (e.getTarget() instanceof Player player) {
                if (AranarthUtils.isWearingArmorType(player, "aquatic")) {
                    e.setCancelled(true);
                }
            }
        }
    }
}
