package com.aearost.aranarthcore.event.listener.misc;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.abilities.airbending.spiritual.PastLives;
import com.aearost.aranarthcore.enums.Month;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.objects.Dominion;
import com.aearost.aranarthcore.objects.DominionPermission;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.DateUtils;
import com.aearost.aranarthcore.utils.DefenderUtils;
import com.aearost.aranarthcore.utils.DominionUtils;
import com.aearost.aranarthcore.utils.FaeArmorUtils;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.MusicInstrument;
import org.bukkit.entity.ElderGuardian;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.AreaEffectCloudApplyEvent;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.entity.EntityPotionEffectEvent.Action;
import org.bukkit.event.entity.EntityPotionEffectEvent.Cause;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.bukkit.event.entity.LingeringPotionSplashEvent;
import org.bukkit.event.entity.PotionSplashEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionEffectTypeCategory;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public class PotionEffectListener implements Listener {

    private final AranarthCore plugin;
    private static final Map<UUID, UUID> faeThrowerByTarget = new HashMap<>();

    public PotionEffectListener(AranarthCore plugin) {
        this.plugin = plugin;
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    /**
     * Records the Fae Aranarthium wearer who threw a splash potion.
     */
    @EventHandler
    public void onPotionSplash(PotionSplashEvent e) {
        FaeArmorUtils.markSplashHeals(e);
        if (!(e.getEntity().getShooter() instanceof Player thrower)) {
            return;
        }
        if (!AranarthUtils.isWearingArmorType(thrower, "fae")) {
            return;
        }
        UUID throwerUUID = thrower.getUniqueId();
        for (LivingEntity affected : e.getAffectedEntities()) {
            faeThrowerByTarget.put(affected.getUniqueId(), throwerUUID);
        }
        Bukkit.getScheduler().runTaskLater(plugin, () ->
                e.getAffectedEntities().forEach(en -> faeThrowerByTarget.remove(en.getUniqueId())), 1L);
    }

    /**
     * Records the Fae Aranarthium wearer who owns a lingering potion cloud so that
     * dominion-alignment checks can be applied to each affected entity. Refreshed each cloud tick.
     */
    @EventHandler
    public void onAreaEffectCloud(AreaEffectCloudApplyEvent e) {
        FaeArmorUtils.markCloudHeals(e);
        UUID ownerUUID = e.getEntity().getOwnerUniqueId();
        if (Objects.isNull(ownerUUID)) {
            return;
        }
        Player owner = Bukkit.getPlayer(ownerUUID);
        if (Objects.isNull(owner) || !AranarthUtils.isWearingArmorType(owner, "fae")) {
            return;
        }
        for (LivingEntity affected : e.getAffectedEntities()) {
            faeThrowerByTarget.put(affected.getUniqueId(), ownerUUID);
        }
        Bukkit.getScheduler().runTaskLater(plugin, () ->
                e.getAffectedEntities().forEach(en -> faeThrowerByTarget.remove(en.getUniqueId())), 1L);
    }

    /**
     * Carries a Fae Aranarthium Healer's splash lingering potion over to the cloud it leaves.
     *
     * @param e The event.
     */
    @EventHandler
    public void onLingeringPotionSplash(LingeringPotionSplashEvent e) {
        FaeArmorUtils.markHealerCloud(e);
    }

    /**
     * Boosts heals from Fae Aranarthium's Healer's splash potions and from HealingWaters cast by a Fae wearer.
     *
     * @param e The event.
     */
    @EventHandler
    public void onRegainHealth(EntityRegainHealthEvent e) {
        FaeArmorUtils.applySplashBoost(e);
        FaeArmorUtils.applyHealingWatersBoost(e);
    }

    /**
     * Adds functionality to stack potion effects with limits depending on the effect.
     *
     * @param e The event.
     */
    @EventHandler
    public void onPotionAdd(EntityPotionEffectEvent e) {
        PotionEffect oldEffect = e.getOldEffect();
        PotionEffect newEffect = e.getNewEffect();
        // Prevents a new potion effect from being called if the effect already is applied
        // Potions will stack but other forms of applied effects i.e bending passives or beacons will not
        // Potentially could add manual checks i.e if it's a beacon, stack logic and ignore below, preventing infinite recursive calls
        if (e.getAction() == Action.ADDED && e.getCause() == Cause.PLUGIN) {
            if (e.getEntity() instanceof Player player) {
                // Prevent heat stroke effect during Ardorvor
                if (AranarthUtils.isWearingArmorType(player, "scorched") && AranarthUtils.getMonth() == Month.ARDORVOR) {
                    boolean isHeatStroke = newEffect.getType() == PotionEffectType.WEAKNESS || newEffect.getType() == PotionEffectType.MINING_FATIGUE;
                    if (e.getCause() == Cause.PLUGIN && isHeatStroke) {
                        e.setCancelled(true);
                        player.removePotionEffect(PotionEffectType.WEAKNESS);
                        player.removePotionEffect(PotionEffectType.MINING_FATIGUE);
                    }
                }
            }
            return;
        }

        // Only applies beacon effects if there are no Dominion conflicts
        if (e.getCause() == Cause.BEACON && Objects.nonNull(newEffect)) {
            if (e.getEntity() instanceof Player player) {
                Dominion dominion = DominionUtils.getPlayerDominion(player.getUniqueId());
                int chunkX = player.getLocation().getChunk().getX();
                int chunkZ = player.getLocation().getChunk().getZ();
                for (int x = chunkX - 1; x <= chunkX + 1; x++) {
                    for (int z = chunkZ - 1; z <= chunkZ + 1; z++) {
                        Chunk chunk = player.getWorld().getChunkAt(x, z);
                        Dominion chunkDominion = DominionUtils.getDominionOfChunk(chunk);

                        if (Objects.isNull(chunkDominion)) {
                            continue;
                        }

                        if (Objects.isNull(dominion)) {
                            e.setCancelled(true);
                            return;
                        }

                        boolean isSameDominion = dominion.isSameDominion(chunkDominion);
                        boolean isAlliedDominion = dominion.isAllied(chunkDominion);
                        boolean isTrucedDominion = dominion.isTruced(chunkDominion);

                        if (!isSameDominion && !isAlliedDominion && !isTrucedDominion) {
                            e.setCancelled(true);
                            return;
                        }
                    }
                }
            }
        }

        if (Objects.nonNull(newEffect) && newEffect.getType().getCategory() == PotionEffectTypeCategory.HARMFUL) {
            // Do not apply mining fatigue from Elder guardians to exempt players
            if (e.getEntity() instanceof Player player) {
                if (newEffect.getType() == PotionEffectType.MINING_FATIGUE && e.getCause() == Cause.ATTACK) {
                    if (AranarthUtils.isWearingArmorType(player, "aquatic")) {
                        e.setCancelled(true);
                        player.removePotionEffect(PotionEffectType.MINING_FATIGUE);
                        return;
                    }
                    // Cancel if all nearby Elder Guardian defenders have PvP disabled for this player
                    boolean shouldBlock = false;
                    for (Entity nearby : player.getNearbyEntities(60, 60, 60)) {
                        if (!(nearby instanceof ElderGuardian)) {
                            continue;
                        }
                        if (!DefenderUtils.isDefender(nearby.getUniqueId())) {
                            // Wild Elder Guardian - effect is legitimate
                            shouldBlock = false;
                            break;
                        }
                        UUID dominionId = DefenderUtils.getDefenderDominionId(nearby.getUniqueId());
                        Dominion defenderDominion = DominionUtils.getDominionById(dominionId);
                        if (Objects.isNull(defenderDominion) || DominionUtils.hasPermission(player, defenderDominion, DominionPermission.PVP)) {
                            // PvP is enabled against this player - effect is legitimate
                            shouldBlock = false;
                            break;
                        }
                        shouldBlock = true;
                    }
                    if (shouldBlock) {
                        e.setCancelled(true);
                        player.removePotionEffect(PotionEffectType.MINING_FATIGUE);
                        return;
                    }
                }

                AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
                Long lastUsed = aranarthPlayer.getHorns().get(MusicInstrument.DREAM_GOAT_HORN);
                // If the effect of the horn is still active, prevent new effects from being added
                if (Objects.nonNull(lastUsed) && (lastUsed + 5000 > System.currentTimeMillis())) {
                    e.setCancelled(true);
                    return;
                }
            }
        }

        if (e.getEntity() instanceof LivingEntity entity) {
            // Do not apply stacking in the arena world
            if (entity.getWorld().getName().startsWith("arena")) {
                return;
            }

            if (e.getCause() == Cause.PLUGIN && DateUtils.isWinterMonth(AranarthUtils.getMonth())) {
                if (e.getEntity() instanceof Player player) {
                    if (AranarthUtils.isWearingArmorType(player, "scorched")) {
                        // If it is the slowness applied by winter months
                        boolean applyingWithoutExistingSlowness = Objects.isNull(oldEffect)
                                && Objects.nonNull(newEffect)
                                && newEffect.getType() == PotionEffectType.SLOWNESS;
                        boolean applyingWithExistingSlowness = Objects.nonNull(oldEffect)
                                && oldEffect.getType() == PotionEffectType.SLOWNESS
                                && Objects.nonNull(newEffect)
                                && newEffect.getType() == PotionEffectType.SLOWNESS;

                        if (applyingWithoutExistingSlowness || applyingWithExistingSlowness) {
                            e.setCancelled(true);
                            return;
                        }
                    }
                }
            }

            // Invisibility has no meaningful amplifier difference
            if (Objects.nonNull(newEffect) && newEffect.getType() == PotionEffectType.INVISIBILITY) {
                return;
            }

            // Do not proceed if there is not a new effect being applied
            if (Objects.isNull(newEffect)) {
                // Allow proceeding only for instant health arrows
                if (e.getCause() != Cause.ARROW && Objects.nonNull(oldEffect) && oldEffect.getType() != PotionEffectType.INSTANT_HEALTH) {
                    return;
                }
            }

            // Determine whether the Fae Aranarthium elevated cap applies
            boolean effectiveFae = resolveEffectiveFae(e, entity, newEffect);
            if (e.isCancelled()) {
                return;
            }

            newEffect = applyStrigavorBuff(e);

            // If the player currently has that same effect and is re-applying it
            if (Objects.nonNull(oldEffect) && Objects.nonNull(newEffect)) {
                int stackedAmplifier = getStackedAmplifier(oldEffect, newEffect);
                int uncappedAmplifier = stackedAmplifier;

                // Do not apply aranarthium armor or beacon effects if player already has the effect
                // If the effect is coming from an arrow, allow it to stack
                if (e.getCause() == Cause.PLUGIN || e.getCause() == Cause.BEACON) {
                    if (entity instanceof Player player) {
                        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
                        if (aranarthPlayer.isHitByTippedArrow()) {
                            aranarthPlayer.setHitByTippedArrow(false);
                            AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                        } else if (aranarthPlayer.isUsingGoatHorn()) {
                            aranarthPlayer.setUsingGoatHorn(false);
                            AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                        } else {
                            return;
                        }
                    } else {
                        return;
                    }
                }
                // Adds amplifier restrictions based on the potion's type
                stackedAmplifier = determineEffectAmplifierRestriction(stackedAmplifier, newEffect.getType(), effectiveFae);
                stackedAmplifier = applySzetoBoost(entity, e.getCause(), newEffect.getType(), stackedAmplifier, effectiveFae);
                int duration = getExtendedDuration(oldEffect, newEffect, uncappedAmplifier, stackedAmplifier);
                // This will call the event recursively
                entity.addPotionEffect(new PotionEffect(newEffect.getType(), duration, stackedAmplifier));
            } else {
                // Must disable the hit by tipped arrow variable and manually apply instant health
                if (entity instanceof Player player) {
                    AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
                    if (aranarthPlayer.isHitByTippedArrow()) {
                        aranarthPlayer.setHitByTippedArrow(false);
                        AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);

                        // Must be applied manually
                        if (oldEffect.getType() == PotionEffectType.INSTANT_HEALTH) {
                            double newHealth = player.getHealth();
                            if (oldEffect.getAmplifier() == 0) {
                                newHealth += 4;
                            } else if (oldEffect.getAmplifier() == 1) {
                                newHealth += 8;
                            } else {
                                // Strigavor buffed it to be amplified III
                                newHealth += 12;
                            }

                            if (newHealth > 20) {
                                newHealth = 20;
                            }
                            player.setHealth(newHealth);
                            return;
                        }
                    }
                }

                if (Objects.nonNull(newEffect)) {
                    int stackedAmplifier = getStackedAmplifier(oldEffect, newEffect);
                    // Adds amplifier restrictions based on the potion's type
                    stackedAmplifier = determineEffectAmplifierRestriction(stackedAmplifier, newEffect.getType(), effectiveFae);
                    stackedAmplifier = applySzetoBoost(entity, e.getCause(), newEffect.getType(), stackedAmplifier, effectiveFae);
                    // This will call the event recursively
                    entity.addPotionEffect(new PotionEffect(newEffect.getType(), newEffect.getDuration(), stackedAmplifier));
                }
            }
        }
    }

    /**
     * Determines whether the Fae Aranarthium elevated cap applies for this effect application.
     *
     * @param e The event.
     * @param entity The entity receiving the effect.
     * @param newEffect The effect being applied, or null.
     * @return True if the Fae Aranarthium elevated cap should be applied.
     */
    private boolean resolveEffectiveFae(EntityPotionEffectEvent e, LivingEntity entity, PotionEffect newEffect) {
        Cause cause = e.getCause();

        if (cause == Cause.POTION_SPLASH || cause == Cause.AREA_EFFECT_CLOUD) {
            UUID throwerUUID = faeThrowerByTarget.get(entity.getUniqueId());
            if (Objects.isNull(throwerUUID)) {
                return false;
            }
            Player faePlayer = Bukkit.getPlayer(throwerUUID);
            if (Objects.isNull(faePlayer) || !AranarthUtils.isWearingArmorType(faePlayer, "fae")) {
                return false;
            }
            if (Objects.isNull(newEffect)) {
                return false;
            }

            PotionEffectTypeCategory category = newEffect.getType().getCategory();
            if (category == PotionEffectTypeCategory.BENEFICIAL) {
                if (entity instanceof Player targetPlayer) {
                    if (DominionUtils.isNegativelyAligned(faePlayer, targetPlayer)) {
                        e.setCancelled(true);
                        return false;
                    }
                    return DominionUtils.isPositivelyAligned(faePlayer, targetPlayer);
                }
                // Mobs are always negatively-aligned - cancel beneficial effects
                e.setCancelled(true);
                return false;
            } else if (category == PotionEffectTypeCategory.HARMFUL) {
                if (entity instanceof Player targetPlayer) {
                    if (DominionUtils.isPositivelyAligned(faePlayer, targetPlayer)) {
                        e.setCancelled(true);
                        return false;
                    }
                    return DominionUtils.isNegativelyAligned(faePlayer, targetPlayer);
                }
                // Mobs are always negatively-aligned - apply Fae harmful boost
                return true;
            }
            return false;
        }

        // For direct application(i.e drinking potion, beacons, etc)
        return entity instanceof Player p && AranarthUtils.isWearingArmorType(p, "fae");
    }

    /**
     * Provides the new amplified stacking the old and new potion effect of the same type.
     *
     * @param oldEffect The old effect.
     * @param newEffect The new effect being applied.
     * @return The new amplifier of the new effect to be used.
     */
    public static int getStackedAmplifier(PotionEffect oldEffect, PotionEffect newEffect) {
        int stackedAmplifier = 0;
        int oldAmplifier = Objects.isNull(oldEffect) ? 0 : oldEffect.getAmplifier();
        int newAmplifier = Objects.isNull(newEffect) ? 0 : newEffect.getAmplifier();

        if (oldAmplifier == 0 && newAmplifier == 0) {
            stackedAmplifier = 1;
        } else if (oldAmplifier == 0 && newAmplifier > 0) {
            stackedAmplifier = newAmplifier + 1;
        } else if (oldAmplifier > 0 && newAmplifier == 0) {
            stackedAmplifier = oldAmplifier + 1;
        } else if (oldAmplifier > 0 && newAmplifier > 0) {
            stackedAmplifier = oldAmplifier + newAmplifier + 1;
        }
        return stackedAmplifier;
    }

    /**
     * If the player has Szeto active, adds +1 amplifier to beneficial effects from potion sources,
     * then re-applies the cap so the result never exceeds the type's limit.
     */
    private int applySzetoBoost(LivingEntity entity, Cause cause, PotionEffectType type, int amplifier, boolean effectiveFae) {
        if (!(entity instanceof Player player)) {
            return amplifier;
        }
        if (cause != Cause.POTION_DRINK && cause != Cause.POTION_SPLASH && cause != Cause.AREA_EFFECT_CLOUD) {
            return amplifier;
        }
        if (type.getCategory() != PotionEffectTypeCategory.BENEFICIAL) {
            return amplifier;
        }
        PastLives pl = PastLives.getActiveInstance(player.getUniqueId());
        if (Objects.isNull(pl) || pl.getActiveForm() != PastLives.AvatarForm.SZETO) {
            return amplifier;
        }
        return determineEffectAmplifierRestriction(amplifier + 1, type, effectiveFae);
    }

    /**
     * Buffs to the potion effect during the month of Strigavor.
     * 25% chance of increasing the amplifier by 1, and 25% chance of increasing the duration by 1.5x.
     *
     * @param e The event.
     * @return The potentially buffed potion effect to be applied as the new effect.
     */
    private PotionEffect applyStrigavorBuff(EntityPotionEffectEvent e) {
        PotionEffect newEffect = e.getNewEffect();
        if (shouldAttemptStrigavorBuff(e)) {
            int chance = ThreadLocalRandom.current().nextInt(100);
            // Amplify the effect
            if (chance < 25) {
                return new PotionEffect(newEffect.getType(), newEffect.getDuration(), newEffect.getAmplifier() + 1);
            } else if (chance < 50) {
                // Amplify the duration
                return new PotionEffect(newEffect.getType(), (int) (newEffect.getDuration() * 1.5), newEffect.getAmplifier());
            }
        }
        // Effect will remain the same
        return newEffect;
    }

    /**
     * Determines whether the Strigavor month potion bonus should be applied for this event.
     * Beneficial effects are enhanced during the day and harmful effects at night.
     *
     * @param e The event.
     * @return Whether the Strigavor bonus should be applied.
     */
    private boolean shouldAttemptStrigavorBuff(EntityPotionEffectEvent e) {
        if (AranarthUtils.getMonth() != Month.STRIGAVOR) {
            return false;
        }

        Cause cause = e.getCause();
        if (cause != Cause.POTION_DRINK && cause != Cause.POTION_SPLASH && cause != Cause.AREA_EFFECT_CLOUD) {
            return false;
        }

        String worldName = e.getEntity().getWorld().getName();
        if (worldName.startsWith("world") || AranarthUtils.isSmpWorld(worldName) || worldName.startsWith("resource")) {
            long worldTime = e.getEntity().getWorld().getTime();
            boolean isDaytime = worldTime < 13000;
            PotionEffectTypeCategory category = e.getNewEffect().getType().getCategory();
            boolean isBeneficial = category == PotionEffectTypeCategory.BENEFICIAL;

            return (isBeneficial && isDaytime) || (!isBeneficial && !isDaytime) || category == PotionEffectTypeCategory.NEUTRAL;
        } else {
            return false;
        }
    }

    /**
     * If the stacked amplifier exceeds the cap, extends the existing effect's duration by
     * 50% of the new effect's base duration instead, capped at 4x the base duration.
     *
     * @param oldEffect The existing effect on the entity.
     * @param newEffect The new effect being applied.
     * @param uncappedAmp The stacked amplifier before the cap was applied.
     * @param cappedAmp The stacked amplifier after the cap was applied.
     * @return The duration to use for the new effect application.
     */
    public static int getExtendedDuration(PotionEffect oldEffect, PotionEffect newEffect, int uncappedAmp, int cappedAmp) {
        if (cappedAmp >= uncappedAmp) {
            return newEffect.getDuration();
        }
        if (newEffect.getType() == PotionEffectType.INSTANT_HEALTH || newEffect.getType() == PotionEffectType.INSTANT_DAMAGE) {
            return newEffect.getDuration();
        }
        int baseDuration = newEffect.getDuration();
        int extension = (int) (baseDuration * 0.5);
        int newDuration = Math.max(oldEffect.getDuration(), baseDuration) + extension;
        int maxDuration = baseDuration * 4;
        return Math.min(newDuration, maxDuration);
    }

    /**
     * Limits the amplifier level of each effect based on certain potion types.
     * All types inevitably will be restricted to an amplifier of 10.
     *
     * @param calculatedAmplifier The amplifier value that was calculated.
     * @param type The effect type.
     * @return The amplifier after it has been capped accordingly.
     */
    public static int determineEffectAmplifierRestriction(int calculatedAmplifier, PotionEffectType type) {
        return determineEffectAmplifierRestriction(calculatedAmplifier, type, false);
    }

    /**
     * Limits the amplifier level of each effect based on certain potion types,
     * with elevated caps when the entity is wearing Fae Aranarthium.
     *
     * @param calculatedAmplifier The amplifier value that was calculated.
     * @param type The effect type.
     * @param entity The entity receiving the effect, or null.
     * @return The amplifier after it has been capped accordingly.
     */
    public static int determineEffectAmplifierRestriction(int calculatedAmplifier, PotionEffectType type, LivingEntity entity) {
        boolean wearingFae = entity instanceof Player p && AranarthUtils.isWearingArmorType(p, "fae");
        return determineEffectAmplifierRestriction(calculatedAmplifier, type, wearingFae);
    }

    /**
     * Limits the amplifier level of each effect based on certain potion types,
     * with elevated caps when the Fae Aranarthium bonus applies.
     *
     * @param calculatedAmplifier The amplifier value that was calculated.
     * @param type The effect type.
     * @param wearingFae Whether the Fae Aranarthium elevated caps should be used.
     * @return The amplifier after it has been capped accordingly.
     */
    public static int determineEffectAmplifierRestriction(int calculatedAmplifier, PotionEffectType type, boolean wearingFae) {
        if (type == PotionEffectType.ABSORPTION || type == PotionEffectType.HEALTH_BOOST || type == PotionEffectType.DARKNESS) {
            int max = wearingFae ? 9 : 4;
            if (calculatedAmplifier > max) {
                calculatedAmplifier = max;
            }
        } else if (type == PotionEffectType.LEVITATION) {
            int max = wearingFae ? 7 : 4;
            if (calculatedAmplifier > max) {
                calculatedAmplifier = max;
            }
        } else if (type == PotionEffectType.REGENERATION) {
            int max = wearingFae ? 3 : 2;
            if (calculatedAmplifier > max) {
                calculatedAmplifier = max;
            }
        } else if (type == PotionEffectType.RESISTANCE) {
            if (calculatedAmplifier > 2) {
                calculatedAmplifier = 2;
            }
        } else if (type == PotionEffectType.SLOWNESS) {
            int max = wearingFae ? 5 : 4;
            if (calculatedAmplifier > max) {
                calculatedAmplifier = max;
            }
        } else if (type == PotionEffectType.STRENGTH) {
            int max = wearingFae ? 4 : 2;
            if (calculatedAmplifier > max) {
                calculatedAmplifier = max;
            }
        } else if (type == PotionEffectType.WEAKNESS) {
            if (calculatedAmplifier > 2) {
                calculatedAmplifier = 2;
            }
        } else if (type == PotionEffectType.WITHER) {
            int max = wearingFae ? 4 : 2;
            if (calculatedAmplifier > max) {
                calculatedAmplifier = max;
            }
        } else if (type == PotionEffectType.LUCK) {
            // Hard cap of Luck III, regardless of Fae Aranarthium
            if (calculatedAmplifier > 2) {
                calculatedAmplifier = 2;
            }
        } else {
            int max = wearingFae ? 14 : 9;
            if (calculatedAmplifier > max) {
                calculatedAmplifier = max;
            }
        }

        return calculatedAmplifier;
    }
}
