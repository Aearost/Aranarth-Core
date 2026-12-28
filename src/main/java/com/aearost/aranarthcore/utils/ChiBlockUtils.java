package com.aearost.aranarthcore.utils;

import com.projectkorra.projectkorra.BendingPlayer;
import com.projectkorra.projectkorra.ability.Ability;
import com.projectkorra.projectkorra.chiblocking.QuickStrike;
import com.projectkorra.projectkorra.chiblocking.RapidPunch;
import com.projectkorra.projectkorra.chiblocking.SwiftKick;
import com.projectkorra.projectkorra.chiblocking.passive.ChiPassive;
import com.projectkorra.projectkorra.event.AbilityDamageEntityEvent;
import org.bukkit.entity.Player;

import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Provides the chance for chi strikes to chiblock, including the bonuses of the strike itself and of the attacker's stance.
 */
public class ChiBlockUtils {

    /**
     * Provides the chance for a hit of a Chi ability to chiblock.
     *
     * @param ability The ability that hit.
     * @return The chance, in percent.
     */
    public static double getChance(Ability ability) {
        double chance = ChiPassive.getChance();
        if (ability instanceof QuickStrike quickStrike) {
            chance += quickStrike.getBlockChance();
        } else if (ability instanceof SwiftKick swiftKick) {
            chance += swiftKick.getBlockChance();
        }
        Player attacker = ability.getPlayer();
        return Objects.nonNull(attacker) ? StanceUtils.boostChiBlockChance(attacker, chance) : chance;
    }

    /**
     * Chiblocks a player hit by a chi strike as often as the strike should. ProjectKorra looks for the bonuses on the target
     * instead of the attacker, so its own roll only ever uses the base chance. This rolls for what is missing.
     *
     * @param e The event.
     */
    public static void applyMissingChance(AbilityDamageEntityEvent e) {
        Ability ability = e.getAbility();
        boolean isChiStrike = ability instanceof QuickStrike || ability instanceof SwiftKick || ability instanceof RapidPunch;
        if (!isChiStrike || !(e.getEntity() instanceof Player victim)) {
            return;
        }
        BendingPlayer victimBender = BendingPlayer.getBendingPlayer(victim);
        if (Objects.isNull(victimBender) || victimBender.isChiBlocked()) {
            return;
        }

        if (ThreadLocalRandom.current().nextDouble() < getMissingChance(ChiPassive.getChance(), getChance(ability))) {
            ChiPassive.blockChi(victim);
        }
    }

    /**
     * Provides the chance of a second roll that, together with a first roll of the base chance, succeeds as often as a
     * single roll of the wanted chance.
     *
     * @param baseChance The chance of the first roll, in percent.
     * @param wantedChance The chance that both rolls should add up to, in percent.
     * @return The chance of the second roll, from 0 to 1.
     */
    static double getMissingChance(double baseChance, double wantedChance) {
        if (baseChance >= 100) {
            return 0;
        }
        return Math.clamp((wantedChance - baseChance) / (100.0 - baseChance), 0.0, 1.0);
    }
}
