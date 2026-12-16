package com.aearost.aranarthcore.utils;

import com.projectkorra.projectkorra.BendingPlayer;
import com.projectkorra.projectkorra.ability.CoreAbility;
import com.projectkorra.projectkorra.ability.ElementalAbility;

/**
 * Provides the rules shared by every custom Blood ability.
 */
public class BloodbendingUtils {

    /**
     * Provides whether the bender can bloodbend at the current time in their world, following ProjectKorra's
     * {@code Abilities.Water.Bloodbending.CanOnlyBeUsedAtNight} setting and its
     * {@code bending.water.bloodbending.anytime} bypass. The full moon setting is deliberately not followed, so the
     * custom Blood abilities work every night.
     *
     * @param bendingPlayer The bloodbender.
     * @return True if the bender can bloodbend right now.
     */
    public static boolean canBloodbendNow(BendingPlayer bendingPlayer) {
        if (!CoreAbility.getConfig().getBoolean("Abilities.Water.Bloodbending.CanOnlyBeUsedAtNight")) {
            return true;
        }
        if (bendingPlayer.canBloodbendAtAnytime()) {
            return true;
        }
        return ElementalAbility.isNight(bendingPlayer.getPlayer().getWorld());
    }
}
