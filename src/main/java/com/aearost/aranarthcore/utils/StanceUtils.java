package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.abilities.chiblocking.Stance;
import com.aearost.aranarthcore.bending.RankCanBindHook;
import com.aearost.aranarthcore.enums.StanceForm;
import com.aearost.aranarthcore.event.mob.InvisibilityMobTargetPrevent;
import com.projectkorra.projectkorra.ability.ChiAbility;
import com.projectkorra.projectkorra.ability.CoreAbility;
import com.projectkorra.projectkorra.event.PlayerCooldownChangeEvent;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.entity.EntityTargetEvent.TargetReason;

import java.util.Objects;

/**
 * Provides the effects that the forms of the Stance ability have on hits, chiblocking, cooldowns and mobs.
 */
public class StanceUtils {

    /**
     * Determines whether the player may use the form, which every player can in the arena.
     *
     * @param player The player.
     * @param form The form.
     * @return True if the player may use the form.
     */
    public static boolean isUnlocked(Player player, StanceForm form) {
        return RankCanBindHook.hasRequiredRank(player, form.getRequiredRank());
    }

    /**
     * Provides the form that the player is in.
     *
     * @param player The player.
     * @return The form, or null if the player is not in a stance.
     */
    public static StanceForm getActiveForm(Player player) {
        Stance stance = Stance.getActiveInstance(player.getUniqueId());
        return Objects.nonNull(stance) ? stance.getActiveForm() : null;
    }

    /**
     * Starts the Shadow form's damage bonus when its user is the one to start a fight, which is a hit that combat tags them
     * while they are not tagged yet.
     *
     * @param attacker The player who hit.
     * @param victim The player who was hit.
     */
    public static void handleCombatTag(Player attacker, Player victim) {
        if (attacker.equals(victim) || getActiveForm(attacker) != StanceForm.SHADOW) {
            return;
        }
        if (!AranarthUtils.getPlayer(attacker.getUniqueId()).getCombatLogTime().isEmpty()) {
            return;
        }

        Stance.getActiveInstance(attacker.getUniqueId()).startAmbush();
    }

    /**
     * Scales the damage dealt by a player in the Shadow or Viper form, both by hand and with abilities.
     *
     * @param e The event.
     */
    public static void applyDealtDamage(EntityDamageByEntityEvent e) {
        if (e.isCancelled() || e.getCause() == EntityDamageEvent.DamageCause.THORNS
                || !(e.getDamageSource().getCausingEntity() instanceof Player attacker)) {
            return;
        }
        Stance stance = Stance.getActiveInstance(attacker.getUniqueId());
        if (Objects.isNull(stance)) {
            return;
        }

        if (stance.isAmbushing()) {
            e.setDamage(e.getDamage() * AbilityConfig.getDouble("Stance.Shadow.AmbushDamageMultiplier"));
        } else if (stance.getActiveForm() == StanceForm.VIPER) {
            e.setDamage(e.getDamage() * AbilityConfig.getDouble("Stance.Viper.DamageMultiplier"));
        }
    }

    /**
     * Raises the damage taken by a player in the Warrior form.
     *
     * @param e The event.
     */
    public static void applyTakenDamage(EntityDamageEvent e) {
        if (e.getEntity() instanceof Player player && getActiveForm(player) == StanceForm.WARRIOR) {
            e.setDamage(e.getDamage() * AbilityConfig.getDouble("Stance.Warrior.DamageTakenMultiplier"));
        }
    }

    /**
     * Stores part of the damage taken by a player in the Monk form.
     *
     * @param e The event.
     */
    public static void handleEnduredDamage(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player player)) {
            return;
        }

        Stance stance = Stance.getActiveInstance(player.getUniqueId());
        if (Objects.nonNull(stance)) {
            stance.endure(e.getFinalDamage());
        }
    }

    /**
     * Raises the chance to chiblock of a player in the Acrobat or Viper form.
     *
     * @param player The player.
     * @param chance The chance without the stance, in percent.
     * @return The chance with the stance, in percent.
     */
    public static double boostChiBlockChance(Player player, double chance) {
        StanceForm form = getActiveForm(player);
        if (form == StanceForm.ACROBAT) {
            return chance + AbilityConfig.getDouble("Stance.Acrobat.ChiBlockBoost");
        }
        if (form == StanceForm.VIPER) {
            double boosted = Math.min(chance * AbilityConfig.getDouble("Stance.Viper.ChiBlockMultiplier"),
                    AbilityConfig.getDouble("Stance.Viper.MaxChiBlockChance"));
            // A strike that is above the limit by itself must not get worse
            return Math.max(chance, boosted);
        }
        return chance;
    }

    /**
     * Shortens the Chi cooldowns of a player in the Viper form as they are added.
     *
     * @param e The event.
     */
    public static void applyCooldownBoost(PlayerCooldownChangeEvent e) {
        if (e.getResult() != PlayerCooldownChangeEvent.Result.ADDED || !(e.getPlayer() instanceof Player player)) {
            return;
        }
        // The cooldowns of the forms themselves are not the name of an ability, so they are never shortened
        if (getActiveForm(player) != StanceForm.VIPER || !(CoreAbility.getAbility(e.getAbility()) instanceof ChiAbility)) {
            return;
        }

        e.setCooldown(Math.round(e.getCooldown() * AbilityConfig.getDouble("Stance.Viper.CooldownMultiplier")));
    }

    /**
     * Keeps mobs from noticing a player in the Shadow form who is not close to them. Mobs that were provoked, bosses and
     * Wardens are not fooled.
     *
     * @param e The event.
     */
    public static void preventShadowTarget(EntityTargetEvent e) {
        boolean isNoticing = e.getReason() == TargetReason.CLOSEST_PLAYER || e.getReason() == TargetReason.CLOSEST_ENTITY;
        if (!isNoticing || !(e.getTarget() instanceof Player player) || getActiveForm(player) != StanceForm.SHADOW) {
            return;
        }
        if (InvisibilityMobTargetPrevent.piercesInvisibility(e.getEntity())) {
            return;
        }

        double range = AbilityConfig.getDouble("Stance.Shadow.DetectionRange");
        if (e.getEntity().getLocation().distanceSquared(player.getLocation()) > range * range) {
            e.setCancelled(true);
        }
    }
}
