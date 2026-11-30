package com.aearost.aranarthcore.abilities.earthbending.metalbending;

import com.aearost.aranarthcore.event.listener.grouped.ArenaProtection;
import com.aearost.aranarthcore.utils.AbilityConfig;
import com.aearost.aranarthcore.utils.AranarthBendingUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.McmmoBendingUtils;
import com.projectkorra.projectkorra.ability.AddonAbility;
import com.projectkorra.projectkorra.ability.MetalAbility;
import com.projectkorra.projectkorra.attribute.Attribute;
import com.projectkorra.projectkorra.event.AbilityDamageEntityEvent;
import com.projectkorra.projectkorra.util.DamageHandler;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class MetalBlade extends MetalAbility implements AddonAbility {

    public enum Phase {CHARGING, READY}

    private long chargeDuration;
    private long duration;
    private int maxHits;
    private double weaponDamageRatio;
    private static final double BLADE_HALF_WIDTH = 0.09;
    private static final int BLADE_STEPS = 6;

    private static final Particle.DustOptions BLADE_DUST =
            new Particle.DustOptions(Color.fromRGB(185, 190, 200), 1.0f);
    private static final Particle.DustOptions CHARGE_DUST =
            new Particle.DustOptions(Color.fromRGB(130, 135, 145), 0.6f);
    private static boolean applyingBladeHit = false;
    private static final Map<UUID, MetalBlade> ACTIVE_INSTANCES = new HashMap<>();

    @Attribute(Attribute.COOLDOWN)
    private long cooldown;
    @Attribute(Attribute.DAMAGE)
    private double damage;

    private Phase phase;
    private long chargeStartTime;
    private long readyStartTime;
    private int hitsLanded;

    public MetalBlade(Player player) {
        super(player);

        if (!bPlayer.canBend(this)) {
            return;
        }
        if (!AranarthBendingUtils.hasMetalRequirement(player)) {
            return;
        }
        if (bPlayer.isOnCooldown(this)) {
            return;
        }

        this.cooldown = AbilityConfig.getLong("MetalBlade.Cooldown");
        this.damage = AbilityConfig.getDouble("MetalBlade.Damage");
        this.chargeDuration = AbilityConfig.getLong("MetalBlade.ChargeDuration");
        this.duration = AbilityConfig.getLong("MetalBlade.Duration");
        this.maxHits = AbilityConfig.getInt("MetalBlade.MaxHits");
        this.weaponDamageRatio = AbilityConfig.getDouble("MetalBlade.WeaponDamageRatio");
        this.phase = Phase.CHARGING;
        this.chargeStartTime = System.currentTimeMillis();
        this.hitsLanded = 0;

        ACTIVE_INSTANCES.put(player.getUniqueId(), this);
        this.start();
    }

    @Override
    public void progress() {
        if (player.isDead() || !player.isOnline()) {
            remove();
            return;
        }

        switch (phase) {
            case CHARGING -> progressCharging();
            case READY -> progressReady();
        }
    }

    private void progressCharging() {
        if (!player.isSneaking()) {
            remove();
            return;
        }

        double chargeProgress = Math.min(1.0,
                (double) (System.currentTimeMillis() - chargeStartTime) / chargeDuration);
        spawnBladeParticles(chargeProgress, CHARGE_DUST);

        if (chargeProgress >= 1.0) {
            readyStartTime = System.currentTimeMillis();
            phase = Phase.READY;
            Location loc = player.getLocation();
            player.getWorld().playSound(loc, Sound.ENTITY_IRON_GOLEM_ATTACK, 0.7f, 1.9f);
            player.getWorld().playSound(loc, Sound.BLOCK_METAL_HIT, 1.0f, 1.6f);
        }
    }

    private void progressReady() {
        if (System.currentTimeMillis() - readyStartTime >= duration) {
            endWithCooldown();
            return;
        }

        spawnBladeParticles(1.0, BLADE_DUST);
    }

    /**
     * Draws the metallic blade extending downward from the player's main hand.
     *
     * @param progress Fraction of the blade that has formed (0.0-1.0).
     * @param dust The particle dust options to use for this frame.
     */
    private void spawnBladeParticles(double progress, Particle.DustOptions dust) {
        Vector forward = player.getEyeLocation().getDirection().normalize();
        Vector right = forward.crossProduct(new Vector(0, 1, 0)).normalize();
        Vector down = new Vector(0, -1, 0);

        // Derive the right arm's world-space position from the player's yaw only
        Location feet = player.getLocation();
        double yawRad = Math.toRadians(feet.getYaw());

        // Rotating 90° clockwise in XZ gives the true right arm direction
        Vector armRight = new Vector(-Math.cos(yawRad), 0, -Math.sin(yawRad));

        // Arm is 0.35 blocks to the right of body center, hand sits 0.65 blocks above feet
        Location origin = feet.clone().add(armRight.multiply(0.35)).add(0, 0.65, 0);

        // Blade spine with a gentle taper to a point at the bottom
        int formedSteps = (int) Math.ceil(progress * BLADE_STEPS);
        for (int i = 0; i <= formedSteps; i++) {
            double t = (double) i / BLADE_STEPS;
            Location spineLoc = origin.clone().add(down.clone().multiply(t * 0.4));
            AranarthBendingUtils.spawnParticle(spineLoc.getWorld(), Particle.DUST, spineLoc, 1, 0, 0, 0, 0, dust);

            double halfWidth = BLADE_HALF_WIDTH * (1.0 - t);
            if (halfWidth > 0.015) {
                AranarthBendingUtils.spawnParticle(spineLoc.getWorld(), Particle.DUST,
                        spineLoc.clone().add(right.clone().multiply(halfWidth)),
                        1, 0, 0, 0, 0, dust);
                AranarthBendingUtils.spawnParticle(spineLoc.getWorld(), Particle.DUST,
                        spineLoc.clone().subtract(right.clone().multiply(halfWidth)),
                        1, 0, 0, 0, 0, dust);
            }
        }
    }

    /**
     * Cancels the vanilla damage and replaces it with the blade's ability damage.
     *
     * @param entity The living entity that was struck.
     * @param event The entity damage event to cancel.
     */
    public void onMeleeHit(LivingEntity entity, EntityDamageByEntityEvent event) {
        if (applyingBladeHit) {
            return;
        }

        if (isWeapon(player.getInventory().getItemInMainHand().getType())) {
            // The weapon still hits normally, but the blade is not consumed if its bonus was blocked
            if (!applyWeaponBonus(entity, event)) {
                return;
            }
        } else {
            applyingBladeHit = true;
            event.setCancelled(true);
            DamageHandler.damageEntity(entity, this.damage, this);
            applyingBladeHit = false;
        }

        Location impactLoc = entity.getLocation().add(0, entity.getHeight() * 0.5, 0);
        AranarthBendingUtils.spawnParticle(impactLoc.getWorld(), Particle.DUST, impactLoc, 8, 0.12, 0.18, 0.12, 0, BLADE_DUST);
        impactLoc.getWorld().playSound(impactLoc, Sound.ENTITY_IRON_GOLEM_ATTACK, 1.0f, 1.9f);
        impactLoc.getWorld().playSound(impactLoc, Sound.BLOCK_METAL_HIT, 0.8f, 2.0f);

        hitsLanded++;
        if (hitsLanded >= maxHits) {
            endWithCooldown();
        }
    }

    /**
     * Keeps the weapon's vanilla damage and adds a fraction of the blade's damage on top of it.
     *
     * @param entity The living entity that was struck.
     * @param event The vanilla melee damage event to add the bonus to.
     * @return Whether the bonus was applied.
     */
    private boolean applyWeaponBonus(LivingEntity entity, EntityDamageByEntityEvent event) {
        if (entity.hasMetadata("BendingImmunity")) {
            return false;
        }

        AbilityDamageEntityEvent bonusEvent = new AbilityDamageEntityEvent(entity, this, this.damage * weaponDamageRatio, false);
        Bukkit.getPluginManager().callEvent(bonusEvent);

        // No separate damage event follows this calculation, so the arena cap must not leak onto the weapon hit
        ArenaProtection.clearPendingArenaCap(entity.getUniqueId());
        // The weapon hit is still a normal melee hit, so mcMMO keeps applying its skills to it
        McmmoBendingUtils.clear(entity);

        if (bonusEvent.isCancelled()) {
            return false;
        }

        double bonus = Math.max(0, bonusEvent.getDamage());
        event.setDamage(event.getDamage() + bonus);
        return true;
    }

    /**
     * Determines whether the material is a melee weapon that keeps its own damage while the blade is active.
     *
     * @param type The material held in the player's main hand.
     * @return Whether the material is a melee weapon.
     */
    private static boolean isWeapon(Material type) {
        String name = type.name();
        return name.endsWith("_SWORD") || name.endsWith("_AXE") || name.endsWith("_SPEAR")
                || type == Material.MACE || type == Material.TRIDENT;
    }

    public void endWithCooldown() {
        bPlayer.addCooldown(this);
        remove();
    }

    public void cancelInstantly() {
        remove();
    }

    @Override
    public void remove() {
        ACTIVE_INSTANCES.remove(player.getUniqueId());
        super.remove();
    }

    @Override
    public void stop() {
        ACTIVE_INSTANCES.clear();
    }

    public static boolean hasActiveInstance(UUID uuid) {
        return ACTIVE_INSTANCES.containsKey(uuid);
    }

    public static MetalBlade getActiveInstance(UUID uuid) {
        return ACTIVE_INSTANCES.get(uuid);
    }

    public Phase getPhase() {
        return phase;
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
    public long getCooldown() {
        return this.cooldown;
    }

    @Override
    public Location getLocation() {
        return player.getLocation();
    }

    @Override
    public String getName() {
        return "MetalBlade";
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
        return "Condense metal into a deadly blade along your arm," +
                "empowering your next three melee strikes with razor-sharp force.\n"
                + ChatUtils.translateToColor("&fUsage: Hold Sneak (charge) > Left-Click (up to 3)");
    }
}
