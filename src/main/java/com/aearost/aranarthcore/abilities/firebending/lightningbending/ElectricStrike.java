package com.aearost.aranarthcore.abilities.firebending.lightningbending;

import com.aearost.aranarthcore.utils.AbilityConfig;
import com.aearost.aranarthcore.utils.AranarthBendingUtils;
import com.aearost.aranarthcore.utils.BendingMotionUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.projectkorra.projectkorra.GeneralMethods;
import com.projectkorra.projectkorra.ability.AddonAbility;
import com.projectkorra.projectkorra.ability.LightningAbility;
import com.projectkorra.projectkorra.attribute.Attribute;
import com.projectkorra.projectkorra.util.DamageHandler;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

public class ElectricStrike extends LightningAbility implements AddonAbility {

    public enum Phase {CHARGING, TRAVELING, FIZZLING}

    private static final double STEP = 0.2;
    private static final long FIZZLE_DURATION_MS = 1200L;

    private static final Map<UUID, ElectricStrike> ACTIVE_INSTANCES = new HashMap<>();
    private static final Set<UUID> PENDING_CHARGES = new HashSet<>();

    @Attribute(Attribute.DAMAGE)
    private double damage;
    @Attribute(Attribute.COOLDOWN)
    private long cooldown;
    @Attribute(Attribute.RANGE)
    private double range;
    private long chargeDuration;
    private double speed;
    private double hitRadius;
    private double aoeRadius;
    private double aoeDamageMultiplier;

    private Phase phase;
    private long chargeStart;
    private boolean chargeComplete;
    private Vector direction;
    private Location shotLocation;
    private double distanceTraveled;
    private long fizzleStart;
    private Location fizzleLocation;

    public ElectricStrike(Player player) {
        super(player);

        if (!bPlayer.canBend(this) || hasActiveInstance(player.getUniqueId())) {
            return;
        }
        if (!PENDING_CHARGES.remove(player.getUniqueId())) {
            return;
        }

        damage = AbilityConfig.getDouble("ElectricStrike.Damage");
        cooldown = AbilityConfig.getLong("ElectricStrike.Cooldown");
        range = AbilityConfig.getDouble("ElectricStrike.Range");
        chargeDuration = AbilityConfig.getLong("ElectricStrike.ChargeDuration");
        speed = AbilityConfig.getDouble("ElectricStrike.Speed");
        hitRadius = AbilityConfig.getDouble("ElectricStrike.HitRadius");
        aoeRadius = AbilityConfig.getDouble("ElectricStrike.AoeRadius");
        aoeDamageMultiplier = AbilityConfig.getDouble("ElectricStrike.AoeDamageMultiplier");

        phase = Phase.CHARGING;
        chargeStart = System.currentTimeMillis();
        chargeComplete = false;

        ACTIVE_INSTANCES.put(player.getUniqueId(), this);
        start();
    }

    @Override
    public void progress() {
        if (player.isDead() || !player.isOnline()) {
            remove();
            return;
        }
        if (!bPlayer.canBendIgnoreCooldowns(this)) {
            remove();
            return;
        }

        switch (phase) {
            case CHARGING -> progressCharging();
            case TRAVELING -> progressTraveling();
            case FIZZLING -> progressFizzling();
        }
    }

    private void progressCharging() {
        if (!player.isSneaking()) {
            remove();
            return;
        }

        spawnChargingParticles();

        if (!chargeComplete && System.currentTimeMillis() - chargeStart >= chargeDuration) {
            chargeComplete = true;
            player.getWorld().playSound(player.getLocation(), Sound.ENTITY_LIGHTNING_BOLT_IMPACT, 0.4f, 2.0f);
        }
    }

    public void onSneakRelease() {
        if (!chargeComplete) {
            remove();
            return;
        }
        direction = player.getEyeLocation().getDirection().normalize();
        shotLocation = player.getEyeLocation().clone();
        distanceTraveled = 0.0;
        phase = Phase.TRAVELING;
        shotLocation.getWorld().playSound(shotLocation, Sound.ENTITY_BEE_HURT, 0.6f, 0.2f);
        BendingMotionUtils.play(this);
    }

    private void progressTraveling() {
        double remaining = speed;
        int stepIndex = 0;

        while (remaining > 0) {
            double step = Math.min(STEP, remaining);
            shotLocation.add(direction.clone().multiply(step));
            distanceTraveled += step;
            remaining -= step;

            spawnBoltParticle(shotLocation, stepIndex++);

            if (Math.random() < 0.12) {
                shotLocation.getWorld().playSound(shotLocation, Sound.ENTITY_BEE_HURT, 0.5f, 0.2f);
            }

            if (distanceTraveled > range) {
                endWithCooldown();
                return;
            }

            if (!isTransparent(shotLocation.getBlock())) {
                triggerImpactAoe(shotLocation, null);
                startFizzle(shotLocation);
                return;
            }

            LivingEntity hit = checkEntityHit(shotLocation);
            if (Objects.nonNull(hit)) {
                triggerImpactAoe(shotLocation, hit);
                startFizzle(shotLocation);
                return;
            }
        }
    }

    /**
     * Checks for a living entity within hit radius of the given location.
     * Returns the hit entity, or null if none was found.
     */
    private LivingEntity checkEntityHit(Location loc) {
        for (Entity entity : loc.getWorld().getNearbyEntities(loc, hitRadius, hitRadius, hitRadius)) {
            if (!(entity instanceof LivingEntity living) || entity.equals(player)) {
                continue;
            }

            DamageHandler.damageEntity(living, damage, this);

            for (int k = 0; k < 8; k++) {
                Particle.DustOptions dust = (k % 2 == 0)
                        ? AranarthBendingUtils.LIGHTNING_DUST_BRIGHT
                        : AranarthBendingUtils.LIGHTNING_DUST_BLUE;
                AranarthBendingUtils.spawnParticle(entity.getLocation().getWorld(), Particle.DUST, entity.getLocation(), 1,
                        Math.random() * 0.4, Math.random() * living.getHeight() * 0.5, Math.random() * 0.4, 0, dust);
            }

            entity.getWorld().playSound(entity.getLocation(), Sound.ENTITY_BEE_HURT, 0.8f, 0.2f);
            player.getWorld().playSound(player.getLocation(), Sound.ENTITY_BEE_HURT, 0.6f, 0.2f);
            return living;
        }
        return null;
    }

    /**
     * Spawns an AOE electric cloud at the impact location, damaging all nearby entities.
     * The directHit entity (if any) is excluded to avoid double damage from the primary hit.
     */
    private void triggerImpactAoe(Location loc, LivingEntity directHit) {
        // Cloud particle burst
        for (int i = 0; i < 40; i++) {
            Particle.DustOptions dust = (i % 2 == 0)
                    ? AranarthBendingUtils.LIGHTNING_DUST_BRIGHT
                    : AranarthBendingUtils.LIGHTNING_DUST_BLUE;
            double rx = (Math.random() - 0.5) * aoeRadius * 2;
            double ry = (Math.random() - 0.5) * aoeRadius * 2;
            double rz = (Math.random() - 0.5) * aoeRadius * 2;
            AranarthBendingUtils.spawnParticle(loc.getWorld(), Particle.DUST, loc.clone().add(rx, ry, rz), 1, 0, 0, 0, 0, dust);
        }
        AranarthBendingUtils.spawnParticle(loc.getWorld(), Particle.ELECTRIC_SPARK, loc, 40, aoeRadius * 0.4, aoeRadius * 0.4, aoeRadius * 0.4, 0.05);
        loc.getWorld().playSound(loc, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 0.7f, 1.8f);

        // Damage all nearby entities (reduced damage for AOE)
        for (Entity entity : loc.getWorld().getNearbyEntities(loc, aoeRadius, aoeRadius, aoeRadius)) {
            if (!(entity instanceof LivingEntity living) || entity.equals(player)) {
                continue;
            }
            if (entity.equals(directHit)) {
                continue;
            }

            DamageHandler.damageEntity(living, damage * aoeDamageMultiplier, this);

            for (int k = 0; k < 6; k++) {
                Particle.DustOptions dust = (k % 2 == 0)
                        ? AranarthBendingUtils.LIGHTNING_DUST_BRIGHT
                        : AranarthBendingUtils.LIGHTNING_DUST_BLUE;
                AranarthBendingUtils.spawnParticle(entity.getLocation().getWorld(), Particle.DUST, entity.getLocation(), 1,
                        Math.random() * 0.4, Math.random() * living.getHeight() * 0.5, Math.random() * 0.4, 0, dust);
            }
            entity.getWorld().playSound(entity.getLocation(), Sound.ENTITY_BEE_HURT, 0.6f, 0.2f);
        }
    }

    private void startFizzle(Location loc) {
        fizzleLocation = loc.clone();
        fizzleStart = System.currentTimeMillis();
        phase = Phase.FIZZLING;
    }

    private void progressFizzling() {
        long elapsed = System.currentTimeMillis() - fizzleStart;
        if (elapsed >= FIZZLE_DURATION_MS) {
            endWithCooldown();
            return;
        }

        double progress = (double) elapsed / FIZZLE_DURATION_MS;

        // Erratic electric sparks that thin out as the fizzle dies
        int sparkCount = (int) (5 * (1.0 - progress * 0.6));
        for (int i = 0; i < sparkCount; i++) {
            double rx = (Math.random() - 0.5) * aoeRadius * 1.6;
            double ry = (Math.random() - 0.5) * aoeRadius * 1.0;
            double rz = (Math.random() - 0.5) * aoeRadius * 1.6;
            AranarthBendingUtils.spawnParticle(fizzleLocation.getWorld(), Particle.ELECTRIC_SPARK,
                    fizzleLocation.clone().add(rx, ry, rz), 1, 0, 0, 0, 0.03);
        }

        // Occasional dust flickers
        if (Math.random() < 0.55 - progress * 0.3) {
            Particle.DustOptions dust = (Math.random() < 0.5)
                    ? AranarthBendingUtils.LIGHTNING_DUST_BRIGHT
                    : AranarthBendingUtils.LIGHTNING_DUST_BLUE;
            double rx = (Math.random() - 0.5) * aoeRadius;
            double ry = (Math.random() - 0.5) * aoeRadius * 0.8;
            double rz = (Math.random() - 0.5) * aoeRadius;
            AranarthBendingUtils.spawnParticle(fizzleLocation.getWorld(), Particle.DUST,
                    fizzleLocation.clone().add(rx, ry, rz), 1, 0, 0, 0, 0, dust);
        }

        // Intermittent buzzing crackle that fades
        if (Math.random() < 0.18 * (1.0 - progress)) {
            fizzleLocation.getWorld().playSound(fizzleLocation, Sound.ENTITY_BEE_HURT,
                    0.35f * (float) (1.0 - progress), 0.15f + (float) (Math.random() * 0.25));
        }
    }

    /**
     * Spawns a lightning particle at the given bolt position, alternating between
     * LIGHTNING_DUST_BRIGHT and LIGHTNING_DUST_BLUE to match the Discharge visual style.
     *
     * @param pos World position of the particle.
     * @param stepIndex Current sub-step index, used to alternate dust colors.
     */
    private void spawnBoltParticle(Location pos, int stepIndex) {
        Particle.DustOptions dust = (stepIndex % 2 == 0)
                ? AranarthBendingUtils.LIGHTNING_DUST_BRIGHT
                : AranarthBendingUtils.LIGHTNING_DUST_BLUE;
        AranarthBendingUtils.spawnParticle(pos.getWorld(), Particle.DUST, pos, 1, 0.02, 0.02, 0.02, 0, dust);
        if (Math.random() < 0.3) {
            AranarthBendingUtils.spawnParticle(pos.getWorld(), Particle.ELECTRIC_SPARK, pos, 1, 0.02, 0.02, 0.02, 0.0);
        }
    }

    private void spawnChargingParticles() {
        Location hand = GeneralMethods.getRightSide(player.getLocation(), 0.55)
                .add(0, player.getEyeHeight() - 0.5, 0);
        if (chargeComplete) {
            double time = System.currentTimeMillis() / 600.0;
            for (int i = 0; i < 4; i++) {
                double angle = time + (i * Math.PI / 2.0);
                Location p = hand.clone().add(0.22 * Math.cos(angle), 0.0, 0.22 * Math.sin(angle));
                Particle.DustOptions dust = (i % 2 == 0)
                        ? AranarthBendingUtils.LIGHTNING_DUST_BRIGHT
                        : AranarthBendingUtils.LIGHTNING_DUST_BLUE;
                AranarthBendingUtils.spawnParticle(p.getWorld(), Particle.DUST, p, 1, 0, 0, 0, 0, dust);
            }
            if (Math.random() < 0.4) {
                AranarthBendingUtils.spawnParticle(hand.getWorld(), Particle.ELECTRIC_SPARK, hand, 1, 0.08, 0.08, 0.08, 0.01);
            }
        } else {
            if (Math.random() < 0.5) {
                AranarthBendingUtils.spawnParticle(hand.getWorld(), Particle.ELECTRIC_SPARK, hand, 1, 0.06, 0.06, 0.06, 0.01);
            }
            if (Math.random() < 0.3) {
                AranarthBendingUtils.spawnParticle(hand.getWorld(), Particle.DUST, hand, 1, 0.1, 0.1, 0.1, 0, AranarthBendingUtils.LIGHTNING_DUST_BLUE);
            }
        }
    }

    public void endWithCooldown() {
        bPlayer.addCooldown(this);
        remove();
    }

    public static void markPendingCharge(UUID uuid) {
        PENDING_CHARGES.add(uuid);
    }

    public static void clearPendingCharge(UUID uuid) {
        PENDING_CHARGES.remove(uuid);
    }

    public static boolean hasActiveInstance(UUID uuid) {
        return ACTIVE_INSTANCES.containsKey(uuid);
    }

    public static ElectricStrike getActiveInstance(UUID uuid) {
        return ACTIVE_INSTANCES.get(uuid);
    }

    public Phase getPhase() {
        return phase;
    }

    @Override
    public void remove() {
        ACTIVE_INSTANCES.remove(player.getUniqueId());
        super.remove();
    }

    @Override
    public void stop() {
        if (Objects.nonNull(player)) {
            ACTIVE_INSTANCES.remove(player.getUniqueId());
        }
    }

    @Override
    public long getCooldown() {
        return cooldown;
    }

    @Override
    public Location getLocation() {
        return Objects.nonNull(shotLocation) ? shotLocation : player.getLocation();
    }

    @Override
    public boolean isSneakAbility() {
        return true;
    }

    @Override
    public boolean isHarmlessAbility() {
        return false;
    }

    @Override
    public String getName() {
        return "ElectricStrike";
    }

    @Override
    public void load() {
    }

    @Override
    public String getAuthor() {
        return "Aearost";
    }

    @Override
    public String getVersion() {
        return "1.0";
    }

    @Override
    public String getDescription() {
        return "Charge a focused bolt of lightning at your hand, and unleash a precise electric strike.\n" +
                ChatUtils.translateToColor("&fUsage: Hold Sneak (charge) > Release Sneak (to fire)");
    }
}
