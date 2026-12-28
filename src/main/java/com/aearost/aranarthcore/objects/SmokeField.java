package com.aearost.aranarthcore.objects;

import com.aearost.aranarthcore.utils.AranarthBendingUtils;
import com.aearost.aranarthcore.utils.DominionUtils;
import com.aearost.aranarthcore.utils.ScorchedArmorUtils;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Represents the lingering clouds of toxic Combustion smoke a player has created, which blind, nauseate and poison
 * whatever stays inside them. Overlapping clouds of one field never add up their effects.
 */
public class SmokeField {

    /** Milliseconds over which a cloud thins out before it disappears. */
    private static final double FADE_DURATION = 1500.0;

    private final Player caster;
    /** Milliseconds between two rounds of effects on an entity that stays in the smoke. */
    private final long effectInterval;
    private final int baseEffectDurationTicks;
    /** Highest Poison level the smoke builds up to. */
    private final int maxPoisonLevel;
    /** Milliseconds during which a new cloud does not affect its caster. */
    private final long casterGracePeriod;
    /** Whether touching a cloud with any part of the body counts, rather than only standing in it. */
    private final boolean isWholeBodyAffected;

    private final List<SmokeCloud> clouds = new ArrayList<>();
    private final Map<UUID, Long> lastEffectTimes = new HashMap<>();
    private final Map<UUID, Integer> hitCounts = new HashMap<>();

    /**
     * Creates a field without any clouds.
     *
     * @param caster The player who creates the smoke.
     * @param effectInterval The milliseconds between two rounds of effects on an entity that stays in the smoke.
     * @param baseEffectDurationTicks The base duration of the effects in ticks, which grows by a second every round.
     * @param maxPoisonLevel The highest Poison level the smoke builds up to.
     * @param casterGracePeriod The milliseconds during which a new cloud does not affect its caster.
     * @param isWholeBodyAffected Whether touching a cloud with any part of the body counts, rather than only standing in it.
     */
    public SmokeField(Player caster, long effectInterval, int baseEffectDurationTicks, int maxPoisonLevel, long casterGracePeriod,
            boolean isWholeBodyAffected) {
        this.caster = caster;
        this.effectInterval = effectInterval;
        this.baseEffectDurationTicks = baseEffectDurationTicks;
        this.maxPoisonLevel = maxPoisonLevel;
        this.casterGracePeriod = casterGracePeriod;
        this.isWholeBodyAffected = isWholeBodyAffected;
    }

    /**
     * Adds a cloud of smoke to the field.
     *
     * @param center The center of the cloud.
     * @param lifespan How long the cloud lingers, in milliseconds.
     */
    public void addCloud(Location center, long lifespan) {
        clouds.add(new SmokeCloud(center.clone(), System.currentTimeMillis(), lifespan));
    }

    /**
     * Removes the clouds that have expired, then draws the remaining ones and affects whatever is inside them.
     *
     * @param radius The radius of a fully expanded cloud.
     */
    public void tick(double radius) {
        clouds.removeIf(SmokeCloud::isExpired);
        for (SmokeCloud cloud : clouds) {
            spawnParticles(cloud, radius);
        }
        applyEffects(radius);
    }

    private void spawnParticles(SmokeCloud cloud, double fullRadius) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        double radius = fullRadius * cloud.getExpansionFactor();
        double fadeFactor = Math.min(1.0, (cloud.lifespan() - cloud.getAge()) / FADE_DURATION);
        int count = (int) Math.max(1, Math.round(5 * fadeFactor));

        for (int i = 0; i < count; i++) {
            // Volume-uniform random point inside the sphere
            double theta = Math.acos(1.0 - 2.0 * random.nextDouble());
            double phi = 2.0 * Math.PI * random.nextDouble();
            double distance = radius * Math.cbrt(random.nextDouble());
            double dx = distance * Math.sin(theta) * Math.cos(phi);
            double dy = distance * Math.cos(theta);
            double dz = distance * Math.sin(theta) * Math.sin(phi);
            Location location = cloud.center().clone().add(dx, dy, dz);
            if (!location.getBlock().getType().isSolid()) {
                Particle particle = random.nextInt(5) == 0 ? Particle.LARGE_SMOKE : Particle.SMOKE;
                AranarthBendingUtils.spawnParticle(location.getWorld(), particle, location, 1, 0, 0, 0, 0.004);
            }
        }
    }

    /**
     * Applies Blindness, Nausea and escalating Poison to every living entity for each interval it stays in the smoke,
     * and forgets the entities that left it.
     */
    private void applyEffects(double fullRadius) {
        long now = System.currentTimeMillis();
        Set<UUID> inSmoke = new HashSet<>();

        for (SmokeCloud cloud : clouds) {
            double radius = fullRadius * cloud.getExpansionFactor();
            for (Entity entity : cloud.center().getWorld().getNearbyEntities(cloud.center(), radius, radius, radius)) {
                if (!(entity instanceof LivingEntity living) || !canAffect(cloud, living, radius)) {
                    continue;
                }

                UUID uuid = living.getUniqueId();
                inSmoke.add(uuid);
                if (living.getWorld().getName().startsWith("arena")) {
                    continue;
                }

                // The first contact only starts the interval
                Long lastEffectTime = lastEffectTimes.putIfAbsent(uuid, now);
                if (Objects.nonNull(lastEffectTime) && now - lastEffectTime >= effectInterval) {
                    lastEffectTimes.put(uuid, now);
                    applyEffects(living, hitCounts.merge(uuid, 1, Integer::sum));
                }
            }
        }

        lastEffectTimes.keySet().retainAll(inSmoke);
        hitCounts.keySet().retainAll(inSmoke);
    }

    private boolean canAffect(SmokeCloud cloud, LivingEntity living, double radius) {
        Vector center = cloud.center().toVector();
        Vector closest = living.getLocation().toVector();
        if (isWholeBodyAffected) {
            BoundingBox body = living.getBoundingBox();
            closest = Vector.getMaximum(body.getMin(), Vector.getMinimum(body.getMax(), center));
        }
        if (closest.distanceSquared(center) > radius * radius) {
            return false;
        }
        if (living.getUniqueId().equals(caster.getUniqueId()) && cloud.getAge() < casterGracePeriod) {
            return false;
        }
        return !(living instanceof Player target) || DominionUtils.canAttackPlayer(caster, target);
    }

    private void applyEffects(LivingEntity living, int hits) {
        int durationTicks = baseEffectDurationTicks + hits * 20;
        int poisonAmplifier = Math.min(hits, maxPoisonLevel) - 1;

        // Scorched Aranarthium wearers in the Nether are never blinded or nauseated by smoke
        if (!ScorchedArmorUtils.isSmokeImmune(living)) {
            living.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, durationTicks, 0, false, true));
            living.addPotionEffect(new PotionEffect(PotionEffectType.NAUSEA, durationTicks, 0, false, true));
        }
        living.addPotionEffect(new PotionEffect(PotionEffectType.POISON, durationTicks, poisonAmplifier, false, true));
    }

    /**
     * Removes every cloud.
     */
    public void clear() {
        clouds.clear();
    }

    /**
     * Provides whether no cloud is left.
     *
     * @return True if the field has no clouds.
     */
    public boolean isEmpty() {
        return clouds.isEmpty();
    }

    /**
     * Provides the center of the oldest cloud.
     *
     * @return The center, or null if there are no clouds.
     */
    public Location getFirstCenter() {
        return clouds.isEmpty() ? null : clouds.getFirst().center();
    }

    /**
     * Represents a settled cloud that lingers in place for its lifespan.
     */
    private record SmokeCloud(Location center, long createdAt, long lifespan) {

        private long getAge() {
            return System.currentTimeMillis() - createdAt;
        }

        private boolean isExpired() {
            return getAge() >= lifespan;
        }

        /**
         * Provides how far the cloud has expanded, going from half to its full radius over its first second.
         */
        private double getExpansionFactor() {
            return 0.5 + 0.5 * Math.min(1.0, getAge() / 1000.0);
        }
    }
}
