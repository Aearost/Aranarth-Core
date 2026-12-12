package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.enums.Weather;
import com.projectkorra.projectkorra.BendingPlayer;
import com.projectkorra.projectkorra.Element;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Biome;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Drowned;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Guardian;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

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
        Set<UUID> current = AranarthiumUtils.findWearers("aquatic");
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
     * Applies the Aquatic set effects: Dolphin's Grace unless WaterArms is bound, Conduit Power and Health Boost, plus
     * Speed and Strength in the rain, in water or in an ocean or river biome.
     *
     * @param player The wearer.
     */
    public static void applySetEffects(Player player) {
        BendingPlayer bendingPlayer = BendingPlayer.getBendingPlayer(player);
        boolean waterArmsBound = Objects.nonNull(bendingPlayer) && bendingPlayer.getAbilities().containsValue("WaterArms");
        if (waterArmsBound) {
            player.removePotionEffect(PotionEffectType.DOLPHINS_GRACE);
        } else {
            player.addPotionEffect(new PotionEffect(PotionEffectType.DOLPHINS_GRACE, 320, 0));
        }
        player.addPotionEffect(new PotionEffect(PotionEffectType.CONDUIT_POWER, 320, 0));
        player.addPotionEffect(new PotionEffect(PotionEffectType.HEALTH_BOOST, 320, 4));
        boolean isRaining = AranarthUtils.getWeather() == Weather.RAIN || AranarthUtils.getWeather() == Weather.THUNDER;
        boolean isInOceanBiome = isAquaticBiome(player.getLocation().getBlock().getBiome());
        if (isRaining || player.isInWater() || isInOceanBiome) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 320, 2));
            player.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 320, 1));
        }
    }

    /**
     * Provides whether the biome is any ocean or river biome.
     */
    private static boolean isAquaticBiome(Biome biome) {
        return biome == Biome.OCEAN || biome == Biome.DEEP_OCEAN
                || biome == Biome.COLD_OCEAN || biome == Biome.DEEP_COLD_OCEAN
                || biome == Biome.FROZEN_OCEAN || biome == Biome.DEEP_FROZEN_OCEAN
                || biome == Biome.LUKEWARM_OCEAN || biome == Biome.DEEP_LUKEWARM_OCEAN
                || biome == Biome.WARM_OCEAN
                || biome == Biome.RIVER || biome == Biome.FROZEN_RIVER;
    }

    /**
     * Shows dripping water around a wearer in the rain or in water, with an occasional water sound for the wearer.
     *
     * @param player The player.
     */
    public static void playAmbience(Player player) {
        if (!isWearer(player)) {
            return;
        }
        boolean isRaining = AranarthUtils.getWeather() == Weather.RAIN || AranarthUtils.getWeather() == Weather.THUNDER;
        if (!isRaining && !player.isInWater()) {
            return;
        }

        Location location = player.getLocation();
        Location above = location.clone().add(0, 0.3, 0);
        AranarthiumUtils.spawn(player, Particle.DRIPPING_WATER, above, 5, 0.3, 0.2, 0.3, 0, null);
        AranarthiumUtils.spawn(player, Particle.RAIN, above, 3, 0.3, 0.2, 0.3, 0, null);
        if (ThreadLocalRandom.current().nextInt(20) == 0) {
            AranarthiumUtils.playWearerSound(player, location, Sound.BLOCK_WATER_AMBIENT, 0.3f, 1.0f);
        }
    }

    /**
     * Adds the Aquatic trident bonus of 2 to 6 hearts to a wearer's thrown or melee trident hit, and marks the target
     * with Bleeding tide.
     *
     * @param e The event.
     * @param attacker The wearer.
     */
    public static void applyTridentDamage(EntityDamageEvent e, Player attacker) {
        DamageType damageType = e.getDamageSource().getDamageType();
        boolean isThrown = damageType == DamageType.TRIDENT;
        boolean isMelee = damageType == DamageType.PLAYER_ATTACK && attacker.getInventory().getItemInMainHand().getType() == Material.TRIDENT;
        if (!isThrown && !isMelee) {
            return;
        }

        e.setDamage(e.getDamage() + ThreadLocalRandom.current().nextInt(6) + 4);
        Location location = attacker.getLocation();
        AranarthiumUtils.playWearerSound(attacker, location, Sound.ENTITY_PLAYER_SPLASH_HIGH_SPEED, 0.6f, 0.8f);
        AranarthiumUtils.playWearerSound(attacker, location, Sound.ENTITY_DOLPHIN_AMBIENT, 0.2f, 1.2f);
        markTarget(attacker, e.getEntity());
    }

    /**
     * Gives a wearer one extra fish when they catch cod, salmon, pufferfish or tropical fish.
     *
     * @param e The event.
     */
    public static void applyExtraFish(PlayerFishEvent e) {
        if (e.getState() != PlayerFishEvent.State.CAUGHT_FISH || !isWearer(e.getPlayer())) {
            return;
        }
        if (!(e.getCaught() instanceof Item caughtItem)) {
            return;
        }

        ItemStack fishItem = caughtItem.getItemStack();
        Material fishType = fishItem.getType();
        if (fishType == Material.COD || fishType == Material.SALMON
                || fishType == Material.PUFFERFISH || fishType == Material.TROPICAL_FISH) {
            fishItem.setAmount(fishItem.getAmount() + 1);
            caughtItem.setItemStack(fishItem);
        }
    }

    /**
     * Cancels a Guardian, Elder Guardian or Drowned targeting a wearer. Defenders follow Dominion PvP rules instead.
     *
     * @param e The event.
     */
    public static void preventMobTarget(EntityTargetEvent e) {
        // Defenders follow dominion PvP rules (handled by DefenderTarget), not this aquatic exemption
        if (DefenderUtils.isDefender(e.getEntity().getUniqueId())) {
            return;
        }
        if (!(e.getEntity() instanceof Guardian) && !(e.getEntity() instanceof Drowned)) {
            return;
        }

        if (e.getTarget() instanceof Player player && isWearer(player)) {
            e.setCancelled(true);
        }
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
        if (!(target instanceof LivingEntity) || target.equals(wearer) || !AranarthiumUtils.isWearingArmorType(wearer, "aquatic")) {
            return;
        }
        if (AranarthiumUtils.isInArena(wearer) || !AranarthiumUtils.hasSubElement(wearer, Element.BLOOD)) {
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
        if (mark.expiresAt() < System.currentTimeMillis() || !isWearer(caster) || AranarthiumUtils.isInArena(caster)) {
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
        if (!brokeFree || !isWearer(caster) || AranarthiumUtils.isInArena(caster)) {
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
        if (!isWearer(caster) || AranarthiumUtils.isInArena(caster) || !target.isValid() || target.isDead()) {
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
