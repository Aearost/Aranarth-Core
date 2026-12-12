package com.aearost.aranarthcore.utils;

import com.projectkorra.projectkorra.BendingPlayer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Handles the effects of Aquatic Aranarthium armor, which is paired with bloodbending.
 */
public class AquaticArmorUtils {

    private static final Set<UUID> wearers = new HashSet<>();
    /** Wearer UUID - the Bleeding tide mark they placed. Each wearer has at most one marked target. */
    private static final Map<UUID, Mark> marks = new HashMap<>();

    /**
     * Updates who is wearing Aquatic Aranarthium, and drops the marks of anyone who took it off.
     */
    public static void refreshWearers() {
        Set<UUID> current = new HashSet<>();
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (AranarthUtils.isWearingArmorType(player, "aquatic")) {
                current.add(player.getUniqueId());
            }
        }

        for (UUID uuid : List.copyOf(wearers)) {
            if (!current.contains(uuid)) {
                wearers.remove(uuid);
                marks.remove(uuid);
            }
        }
        wearers.addAll(current);
    }

    /**
     * Forgets every wearer and mark, used when the plugin is disabled.
     */
    public static void disable() {
        wearers.clear();
        marks.clear();
    }

    /**
     * Provides whether the player is currently wearing a full set of Aquatic Aranarthium.
     *
     * @param player The player.
     * @return True if the player is wearing Aquatic Aranarthium.
     */
    public static boolean isWearer(Player player) {
        return wearers.contains(player.getUniqueId());
    }

    /**
     * Marks the target with Bleeding tide after a trident hit from a bloodbending wearer, replacing any mark the
     * wearer had on another target and refreshing the duration if it was already marked. Nothing is marked in the
     * Arena.
     *
     * @param wearer The player who landed the trident hit.
     * @param target The entity that was hit.
     */
    public static void markTarget(Player wearer, Entity target) {
        if (!(target instanceof LivingEntity) || target.equals(wearer) || !AranarthUtils.isWearingArmorType(wearer, "aquatic")) {
            return;
        }
        if (isInArena(wearer)) {
            return;
        }
        BendingPlayer bendingPlayer = BendingPlayer.getBendingPlayer(wearer);
        if (Objects.isNull(bendingPlayer) || !bendingPlayer.canBloodbend()) {
            return;
        }

        long duration = AbilityConfig.getLong("AquaticArmor.BleedingTideMarkDuration");
        marks.put(wearer.getUniqueId(), new Mark(target.getUniqueId(), System.currentTimeMillis() + duration));
    }

    /**
     * Consumes the caster's Bleeding tide mark if it is on the target, so their Blood ability skips its charge-up.
     *
     * @param caster The bloodbender using the ability.
     * @param target The target of the ability.
     * @return True if the caster's mark was on the target and has now been consumed.
     */
    public static boolean consumeMark(Player caster, LivingEntity target) {
        Mark mark = marks.get(caster.getUniqueId());
        if (Objects.isNull(mark) || !mark.target().equals(target.getUniqueId())) {
            return false;
        }

        marks.remove(caster.getUniqueId());
        if (mark.expiresAt() < System.currentTimeMillis() || !isWearer(caster) || isInArena(caster)) {
            return false;
        }
        AranarthiumEffectsUtils.playBleedingTideConsume(caster, target);
        return true;
    }

    /**
     * Shows each live mark to the wearer who placed it, and drops marks that expired or whose target is gone.
     */
    public static void tickMarks() {
        if (marks.isEmpty()) {
            return;
        }

        long now = System.currentTimeMillis();
        for (Map.Entry<UUID, Mark> entry : List.copyOf(marks.entrySet())) {
            Player wearer = Bukkit.getPlayer(entry.getKey());
            Entity target = Bukkit.getEntity(entry.getValue().target());
            if (entry.getValue().expiresAt() < now || Objects.isNull(wearer) || !(target instanceof LivingEntity livingTarget)
                    || !livingTarget.isValid() || !livingTarget.getWorld().equals(wearer.getWorld())) {
                marks.remove(entry.getKey());
                continue;
            }
            AranarthiumEffectsUtils.playBleedingTideMark(wearer, livingTarget);
        }
    }

    /**
     * Provides the cooldown a Blood ability should get, refunding part of it with Ebb when a wearer's target broke
     * free or died before the ability finished on its own.
     *
     * @param caster The bloodbender whose ability ended.
     * @param cooldown The ability's full cooldown.
     * @param brokeFree True if the ability ended early because the target died or escaped.
     * @return The cooldown to apply.
     */
    public static long getEbbCooldown(Player caster, long cooldown, boolean brokeFree) {
        if (!brokeFree || !isWearer(caster) || isInArena(caster)) {
            return cooldown;
        }
        double refund = Math.clamp(AbilityConfig.getDouble("AquaticArmor.EbbRefund"), 0.0, 1.0);
        return Math.round(cooldown * (1 - refund));
    }

    /**
     * Leaves a living target slowed for a moment after a wearer's Blood ability lets go of them.
     *
     * @param caster The bloodbender whose ability released the target.
     * @param target The released target.
     * @return When the slowness runs out in epoch milliseconds, or 0 if none was applied.
     */
    public static long slowToRecover(Player caster, LivingEntity target) {
        if (!isWearer(caster) || isInArena(caster) || !target.isValid() || target.isDead()) {
            return 0;
        }
        int ticks = AbilityConfig.getInt("AquaticArmor.SlowToRecoverTicks");
        applySlowToRecover(target, ticks);
        return System.currentTimeMillis() + ticks * 50L;
    }

    /**
     * Applies the rest of a Slow to recover effect again, for abilities that clear the target's slowness after
     * releasing them (BloodFreeze's thaw).
     *
     * @param target The released target.
     * @param until When the slowness should run out, in epoch milliseconds, as returned by {@link #slowToRecover}.
     */
    public static void reapplySlowToRecover(LivingEntity target, long until) {
        int remainingTicks = (int) ((until - System.currentTimeMillis()) / 50L);
        if (remainingTicks <= 0 || !target.isValid() || target.isDead()) {
            return;
        }
        applySlowToRecover(target, remainingTicks);
    }

    /**
     * Provides whether the player is in the Arena, where the Aquatic Blood boosts never apply so fights there stay even.
     */
    private static boolean isInArena(Player player) {
        return player.getWorld().getName().startsWith("arena");
    }

    private static void applySlowToRecover(LivingEntity target, int ticks) {
        int amplifier = AbilityConfig.getInt("AquaticArmor.SlowToRecoverAmplifier");
        target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, ticks, amplifier, false, true, true));
    }

    /**
     * Represents a Bleeding tide mark on one target.
     *
     * @param target The marked entity's UUID.
     * @param expiresAt When the mark runs out, in epoch milliseconds.
     */
    private record Mark(UUID target, long expiresAt) {
    }
}
