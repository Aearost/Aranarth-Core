package com.aearost.aranarthcore.event.mob;

import com.aearost.aranarthcore.utils.AquaticArmorUtils;
import com.aearost.aranarthcore.utils.DefenderUtils;
import org.bukkit.entity.Drowned;
import org.bukkit.entity.Guardian;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityTargetEvent;

/**
 * Handles preventing Guardians, Elder Guardians and Drowned from targeting players wearing Aquatic Aranarthium.
 */
public class AquaticTargetPrevent {

    /**
     * Cancels a Guardian, Elder Guardian or Drowned targeting an Aquatic Aranarthium wearer.
     *
     * @param e The event.
     */
    public void execute(EntityTargetEvent e) {
        // Defenders follow dominion PvP rules (handled by DefenderTarget), not this aquatic exemption
        if (DefenderUtils.isDefender(e.getEntity().getUniqueId())) {
            return;
        }
        if (!(e.getEntity() instanceof Guardian) && !(e.getEntity() instanceof Drowned)) {
            return;
        }

        if (e.getTarget() instanceof Player player && AquaticArmorUtils.isWearer(player)) {
            e.setCancelled(true);
        }
    }
}
