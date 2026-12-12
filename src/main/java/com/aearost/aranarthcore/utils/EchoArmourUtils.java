package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.abilities.airbending.soundbending.Amplification;
import com.aearost.aranarthcore.abilities.airbending.soundbending.SoundAbility;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.projectkorra.projectkorra.BendingPlayer;
import org.bukkit.Bukkit;
import org.bukkit.GameEvent;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.Tag;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.entity.Tameable;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.world.GenericGameEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import static com.aearost.aranarthcore.objects.CustomKeys.ECHO_PULSED;

/**
 * Handles the effects of Echo Aranarthium armour, which is paired with soundbending: silence, hearing vibrations to charge
 * Amplification, Resonance, Echoing cooldowns and sonar arrows.
 */
public class EchoArmourUtils {

    private static final double HEARING_RANGE = 8;
    private static final int REVEAL_DURATION_TICKS = 100;
    private static final long REVEAL_SOUND_COOLDOWN_MS = 1000;
    private static final double OCCLUSION_STEP = 0.5;

    private static final Set<UUID> wearers = new HashSet<>();
    private static final Map<UUID, Long> lastRevealSound = new HashMap<>();
    /** Wearer UUID - when Echoing cooldowns last took time off their Sound cooldowns. */
    private static final Map<UUID, Long> lastEchoingCooldowns = new HashMap<>();

    /**
     * Updates who is wearing Echo Aranarthium.
     */
    public static void refreshWearers() {
        Set<UUID> current = new HashSet<>();
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (AranarthUtils.isWearingArmorType(player, "echo")) {
                current.add(player.getUniqueId());
            }
        }

        for (UUID uuid : List.copyOf(wearers)) {
            if (!current.contains(uuid)) {
                wearers.remove(uuid);
                lastRevealSound.remove(uuid);
                lastEchoingCooldowns.remove(uuid);
            }
        }
        wearers.addAll(current);
    }

    /**
     * Forgets every wearer, used when the plugin is disabled.
     */
    public static void disable() {
        wearers.clear();
        lastRevealSound.clear();
        lastEchoingCooldowns.clear();
    }

    /**
     * Provides whether the player is currently wearing a full set of Echo Aranarthium.
     *
     * @param player The player.
     * @return Whether the player is wearing Echo Aranarthium.
     */
    public static boolean isWearer(Player player) {
        return wearers.contains(player.getUniqueId());
    }

    /**
     * Silences every vibration made by a wearer, and lets wearers hear every vibration made near them.
     *
     * @param e The event.
     */
    public static void onGameEvent(GenericGameEvent e) {
        if (wearers.isEmpty() || e.isAsynchronous()) {
            return;
        }
        GameEvent gameEvent = e.getEvent();
        if (!Tag.GAME_EVENT_VIBRATIONS.isTagged(gameEvent)) {
            return;
        }

        Entity source = e.getEntity();
        // Wearers never emit vibrations, so sculk sensors, shriekers and Wardens never pick them up
        if (isMadeByWearer(source)) {
            e.setCancelled(true);
            return;
        }
        // Matches sculk sensors, which ignore careful movements such as sneaking
        if (source instanceof Player player && player.isSneaking() && Tag.GAME_EVENT_IGNORE_VIBRATIONS_SNEAKING.isTagged(gameEvent)) {
            return;
        }

        // Vibrations a wearer caused indirectly can still be heard, but never fully charge Amplification
        boolean canCharge = !isCausedByWearer(source, gameEvent);

        Location origin = e.getLocation();
        for (UUID uuid : List.copyOf(wearers)) {
            Player wearer = Bukkit.getPlayer(uuid);
            if (Objects.isNull(wearer) || wearer.isDead() || wearer.getGameMode() == GameMode.SPECTATOR
                    || !wearer.getWorld().equals(origin.getWorld())) {
                continue;
            }
            Location ear = wearer.getEyeLocation();
            if (ear.distanceSquared(origin) > HEARING_RANGE * HEARING_RANGE || isOccluded(origin, ear)) {
                continue;
            }
            hear(wearer, source, canCharge);
            AranarthiumEffectsUtils.playEchoListen(wearer, origin);
        }
    }

    /**
     * Provides whether a vibration was indirectly caused by a wearer, such as an item they threw, TNT they lit,
     * their pet, or an entity they just damaged.
     */
    private static boolean isCausedByWearer(Entity source, GameEvent gameEvent) {
        if (Objects.isNull(source)) {
            return false;
        }
        if (source instanceof Item item) {
            return Objects.nonNull(item.getThrower()) && wearers.contains(item.getThrower());
        }
        if (source instanceof TNTPrimed tnt) {
            return tnt.getSource() instanceof Player player && wearers.contains(player.getUniqueId());
        }
        if (source instanceof Tameable tameable && Objects.nonNull(tameable.getOwner()) && wearers.contains(tameable.getOwner().getUniqueId())) {
            return true;
        }
        if (gameEvent == GameEvent.ENTITY_DAMAGE || gameEvent == GameEvent.ENTITY_DIE) {
            if (source.getLastDamageCause() instanceof EntityDamageByEntityEvent damageEvent) {
                Entity damager = damageEvent.getDamager();
                if (damager instanceof Projectile projectile && projectile.getShooter() instanceof Player shooter) {
                    return wearers.contains(shooter.getUniqueId());
                }
                return damager instanceof Player player && wearers.contains(player.getUniqueId());
            }
        }
        return false;
    }

    /**
     * Provides whether a vibration was made by a wearer, their projectiles, or anything they are riding.
     */
    private static boolean isMadeByWearer(Entity source) {
        if (Objects.isNull(source)) {
            return false;
        }
        if (source instanceof Player player) {
            return wearers.contains(player.getUniqueId());
        }
        if (source instanceof Projectile projectile && projectile.getShooter() instanceof Player shooter) {
            return wearers.contains(shooter.getUniqueId());
        }
        for (Entity passenger : source.getPassengers()) {
            if (passenger instanceof Player player && wearers.contains(player.getUniqueId())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Provides whether a block that blocks vibrations (i.e wool) is between the two locations, as with sculk sensors.
     */
    private static boolean isOccluded(Location from, Location to) {
        Vector direction = to.toVector().subtract(from.toVector());
        double distance = direction.length();
        if (distance < OCCLUSION_STEP) {
            return false;
        }
        direction.normalize().multiply(OCCLUSION_STEP);
        Location point = from.clone();
        for (double travelled = OCCLUSION_STEP; travelled < distance; travelled += OCCLUSION_STEP) {
            point.add(direction);
            if (Tag.OCCLUDES_VIBRATION_SIGNALS.isTagged(point.getBlock().getType())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Handles a wearer hearing a vibration, which fully charges Amplification (or holds it with Resonance), takes time
     * off their Sound cooldowns and reveals whatever made it.
     *
     * @param canCharge Whether the vibration can charge Amplification and shorten cooldowns, which is false if a wearer
     * caused it.
     */
    private static void hear(Player wearer, Entity source, boolean canCharge) {
        if (canCharge) {
            if (!applyResonance(wearer)) {
                Amplification.echoCharge(wearer);
            }
            applyEchoingCooldowns(wearer);
        }

        if (!SpecialArrowUtils.canReveal(wearer, source)) {
            return;
        }
        if (SpecialArrowUtils.revealTo(wearer, source, REVEAL_DURATION_TICKS)) {
            playRevealSound(wearer);
        }
    }

    /**
     * Holds a soundbending wearer's charged, unused Amplification at its full multiplier for a while with Resonance,
     * when they hear a vibration they did not cause. It never applies in the Arena.
     *
     * @param wearer The wearer.
     * @return True if an Amplification was held, in which case it must not also be Echo charged.
     */
    public static boolean applyResonance(Player wearer) {
        if (!canSoundbend(wearer) || isInArena(wearer)) {
            return false;
        }
        return Amplification.resonate(wearer, AbilityConfig.getLong("EchoArmor.ResonanceDuration"));
    }

    /**
     * Takes time off a soundbending wearer's Sound cooldowns with Echoing cooldowns when they hear a vibration they
     * did not cause, at most once per interval. Amplification is skipped, as its cooldown is what limits how often a
     * noisy area can Echo charge it. It never applies in the Arena.
     *
     * @param wearer The wearer.
     */
    public static void applyEchoingCooldowns(Player wearer) {
        long now = System.currentTimeMillis();
        Long last = lastEchoingCooldowns.get(wearer.getUniqueId());
        if (Objects.nonNull(last) && now - last < AbilityConfig.getLong("EchoArmor.EchoingCooldownsInterval")) {
            return;
        }
        if (!canSoundbend(wearer) || isInArena(wearer)) {
            return;
        }

        long reduction = AbilityConfig.getLong("EchoArmor.EchoingCooldownsReduction");
        if (AranarthBendingUtils.shortenCooldowns(wearer, SoundAbility.SOUND, reduction, "Amplification")) {
            lastEchoingCooldowns.put(wearer.getUniqueId(), now);
        }
    }

    /**
     * Provides whether the player is in the Arena, where the Echo Sound boosts never apply so fights there stay even.
     */
    private static boolean isInArena(Player player) {
        return player.getWorld().getName().startsWith("arena");
    }

    /**
     * Provides whether the player has the Sound sub-element.
     */
    private static boolean canSoundbend(Player player) {
        BendingPlayer bendingPlayer = BendingPlayer.getBendingPlayer(player);
        return Objects.nonNull(bendingPlayer) && bendingPlayer.hasSubElement(SoundAbility.SOUND);
    }

    /**
     * Plays a quiet sculk click to the wearer only when something new is revealed, at most once a second.
     */
    private static void playRevealSound(Player wearer) {
        long now = System.currentTimeMillis();
        Long last = lastRevealSound.get(wearer.getUniqueId());
        if (Objects.nonNull(last) && now - last < REVEAL_SOUND_COOLDOWN_MS) {
            return;
        }
        lastRevealSound.put(wearer.getUniqueId(), now);
        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(wearer.getUniqueId());
        int volume = Objects.isNull(aranarthPlayer) ? 100 : aranarthPlayer.getAranarthiumSoundVolume();
        if (volume > 0) {
            wearer.playSound(wearer, Sound.BLOCK_SCULK_SENSOR_CLICKING, 0.5f * (volume / 100f), 1.4f);
        }
    }

    /**
     * Sends out a sonar pulse where an arrow shot by a wearer lands, only once per arrow.
     *
     * @param arrow The arrow that landed.
     */
    public static void onArrowLand(AbstractArrow arrow) {
        if (!(arrow.getShooter() instanceof Player shooter) || !AranarthUtils.isWearingArmorType(shooter, "echo")) {
            return;
        }
        if (arrow.getPersistentDataContainer().has(ECHO_PULSED)) {
            return;
        }
        arrow.getPersistentDataContainer().set(ECHO_PULSED, PersistentDataType.BOOLEAN, true);
        SpecialArrowUtils.sonarPulse(shooter, arrow.getLocation());
    }
}
