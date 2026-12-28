package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.objects.SmokeField;
import com.projectkorra.projectkorra.GeneralMethods;
import com.projectkorra.projectkorra.ability.Ability;
import com.projectkorra.projectkorra.ability.CombustionAbility;
import com.projectkorra.projectkorra.ability.CoreAbility;
import com.projectkorra.projectkorra.attribute.Attribute;
import com.projectkorra.projectkorra.attribute.AttributeCache;
import com.projectkorra.projectkorra.event.AbilityDamageEntityEvent;
import com.projectkorra.projectkorra.event.AbilityEndEvent;
import com.projectkorra.projectkorra.util.TempBlock;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.lang.reflect.Field;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Predicate;

/**
 * Handles the clouds of toxic smoke that Combustion abilities, including those of other plugins, leave behind where
 * they explode.
 */
public class CombustionSmokeUtils {

    /**
     * How far past its end location an ability looks for the block it hit, in blocks, as some abilities stop right in
     * front of it.
     */
    private static final double IMPACT_REACH = 0.5;
    /** An ability that ends this close to the caster's eyes, in blocks, was still charging rather than launched. */
    private static final double CHARGING_DISTANCE = 1.0;

    /** Lowest and highest the middle of a cloud sits above the ground, in blocks. */
    private static final double MIN_CLOUD_HEIGHT = 0.4;
    private static final double MAX_CLOUD_HEIGHT = 1.6;
    /** Angle between two successive clouds, in radians, which keeps any number of them evenly spread out. */
    private static final double GOLDEN_ANGLE = Math.PI * (3.0 - Math.sqrt(5.0));

    /** Abilities of other plugins that explode wherever they are aimed once sneak is released, even in the air. */
    private static final Set<String> AIMED_EXPLOSIONS = Set.of("Explode");

    /** Active abilities of other plugins that have hurt something other than their caster. */
    private static final Set<Ability> hitCasts = Collections.newSetFromMap(new WeakHashMap<>());
    private static final Map<UUID, SmokeField> fields = new HashMap<>();

    /**
     * Remembers that a Combustion ability of another plugin hurt something, so it leaves smoke behind when it ends.
     *
     * @param e The event.
     */
    public static void trackHit(AbilityDamageEntityEvent e) {
        // Burn damage keeps being credited to an ability after its explosion ended it
        if (!(e.getAbility() instanceof CombustionAbility ability) || !isForeign(ability) || ability.isRemoved()) {
            return;
        }
        if (e.getDamage() > 0 && !e.getEntity().equals(ability.getPlayer())) {
            hitCasts.add(ability);
        }
    }

    /**
     * Leaves smoke where a Combustion ability of another plugin ends, if it ended by hitting an entity or a block, or by
     * exploding where it was aimed.
     *
     * @param e The event.
     */
    public static void leaveSmokeOnEnd(AbilityEndEvent e) {
        // Some abilities remove themselves more than once
        if (!(e.getAbility() instanceof CombustionAbility ability) || !isForeign(ability) || ability.isRemoved()) {
            return;
        }

        boolean hasHitEntity = hitCasts.remove(ability);
        Location location = ability.getLocation();
        if (Objects.isNull(location) || Objects.isNull(location.getWorld())) {
            return;
        }
        if (hasHitEntity || hasExplodedWhereAimed(ability) || hasHitBlock(ability.getPlayer(), location)) {
            leaveSmoke(ability, location);
        }
    }

    /**
     * Provides whether the Combustion ability belongs to another plugin. AranarthCore's own abilities leave their
     * smoke themselves, as they know exactly when they explode.
     */
    private static boolean isForeign(CombustionAbility ability) {
        return Objects.nonNull(ability.getPlayer()) && !RankBoostUtils.isAranarthCoreAbility(ability);
    }

    /**
     * Provides whether the ability is one that explodes where it is aimed, and was released rather than cut short.
     */
    private static boolean hasExplodedWhereAimed(CombustionAbility ability) {
        Player caster = ability.getPlayer();
        return AIMED_EXPLOSIONS.contains(ability.getName()) && caster.isOnline() && !caster.isDead() && !caster.isSneaking();
    }

    /**
     * Provides whether an ability that ended at the location was stopped by a block, rather than cancelled while
     * charging or fizzled out in the air.
     */
    private static boolean hasHitBlock(Player caster, Location location) {
        Location eyeLocation = caster.getEyeLocation();
        if (!caster.isOnline() || caster.isDead() || !location.getWorld().equals(eyeLocation.getWorld())) {
            return false;
        }

        Vector path = location.toVector().subtract(eyeLocation.toVector());
        if (path.lengthSquared() < CHARGING_DISTANCE * CHARGING_DISTANCE) {
            return false;
        }
        return isImpactBlock(location.getBlock()) || isImpactBlock(location.clone().add(path.normalize().multiply(IMPACT_REACH)).getBlock());
    }

    private static boolean isImpactBlock(Block block) {
        // The explosion may already have turned the block it hit into temporary air
        return isGround(block) || TempBlock.isTempBlock(block);
    }

    /**
     * Leaves a few clouds of toxic smoke scattered across the area of an explosion shortly after it, unless the area is
     * protected from the caster. A wider explosion leaves more clouds, and a more damaging one leaves them for longer.
     *
     * @param ability The Combustion ability that exploded.
     * @param center The center of the explosion.
     */
    public static void leaveSmoke(CoreAbility ability, Location center) {
        Player caster = ability.getPlayer();
        if (GeneralMethods.isRegionProtectedFromBuild(ability, center)) {
            return;
        }

        // The ability may be gone or changed by the time the smoke appears
        long lifespan = getLifespan(ability) + ScorchedArmorUtils.getThickSmokeBonus(caster);
        double blastRadius = getHighestAttribute(ability, ScorchedArmorUtils::isBlastRadiusAttribute);
        Location smokeCenter = center.clone();
        long delayTicks = AbilityConfig.getLong("CombustionSmoke.Delay") / 50;
        Bukkit.getScheduler().runTaskLater(AranarthCore.getInstance(), () -> addClouds(caster, smokeCenter, blastRadius, lifespan), delayTicks);
    }

    /**
     * Provides how long the smoke of the ability lingers in milliseconds, based on its damage and kept within the
     * configured limits.
     */
    private static long getLifespan(CoreAbility ability) {
        double lifespan = getHighestAttribute(ability, Attribute.DAMAGE::equalsIgnoreCase) * AbilityConfig.getDouble("CombustionSmoke.LifespanPerDamage");
        return (long) Math.clamp(lifespan, AbilityConfig.getDouble("CombustionSmoke.MinLifespan"), AbilityConfig.getDouble("CombustionSmoke.MaxLifespan"));
    }

    /**
     * Provides the highest current value among the ability's attributes with a matching name, or 0 if it has none.
     */
    private static double getHighestAttribute(CoreAbility ability, Predicate<String> nameFilter) {
        double highest = 0;
        for (AttributeCache attributeCache : CoreAbility.getAttributeCache(ability).values()) {
            if (!nameFilter.test(attributeCache.getAttribute())) {
                continue;
            }

            Field field = attributeCache.getField();
            try {
                if (field.trySetAccessible() && field.get(ability) instanceof Number value) {
                    highest = Math.max(highest, value.doubleValue());
                }
            } catch (IllegalAccessException e) {
                AranarthCore.getInstance().getLogger().warning("Could not read " + attributeCache.getAttribute() + " of "
                        + ability.getName() + ": " + e.getMessage());
            }
        }
        return highest;
    }

    private static void addClouds(Player caster, Location center, double blastRadius, long lifespan) {
        if (!caster.isOnline()) {
            return;
        }

        SmokeField field = fields.get(caster.getUniqueId());
        if (Objects.isNull(field)) {
            field = startField(caster);
        }

        int cloudCount = getCloudCount(blastRadius);
        // The outer edge of the furthest cloud lines up with the edge of the blast
        double spread = Math.max(0, blastRadius - AbilityConfig.getDouble("CombustionSmoke.PuffRadius"));
        double startAngle = ThreadLocalRandom.current().nextDouble(2.0 * Math.PI);
        for (int i = 0; i < cloudCount; i++) {
            double angle = startAngle + i * GOLDEN_ANGLE;
            double distance = spread * Math.sqrt((double) i / Math.max(1, cloudCount - 1));
            field.addCloud(findCloudCenter(center, distance * Math.cos(angle), distance * Math.sin(angle), blastRadius), lifespan);
        }
    }

    /**
     * Creates the caster's smoke field and keeps it going until its last cloud is gone or the caster logs off. All
     * explosions of a caster share it, so the smoke of quick successive blasts does not add up.
     */
    private static SmokeField startField(Player caster) {
        SmokeField field = new SmokeField(caster, AbilityConfig.getLong("CombustionSmoke.EffectInterval"),
                AbilityConfig.getInt("CombustionSmoke.BaseEffectDurationTicks"), AbilityConfig.getInt("CombustionSmoke.MaxPoisonLevel"), 0, true);
        fields.put(caster.getUniqueId(), field);

        new BukkitRunnable() {
            @Override
            public void run() {
                if (caster.isOnline()) {
                    field.tick(AbilityConfig.getDouble("CombustionSmoke.PuffRadius"));
                } else {
                    field.clear();
                }

                if (field.isEmpty()) {
                    fields.remove(caster.getUniqueId(), field);
                    cancel();
                }
            }
        }.runTaskTimer(AranarthCore.getInstance(), 1L, 1L);
        return field;
    }

    /**
     * Provides how many clouds an explosion of the given radius leaves.
     */
    private static int getCloudCount(double blastRadius) {
        String size = "Small";
        for (String largerSize : List.of("Medium", "Large", "Largest")) {
            if (blastRadius >= AbilityConfig.getDouble("CombustionSmoke." + largerSize + "Radius")) {
                size = largerSize;
            }
        }
        return AbilityConfig.getInt("CombustionSmoke." + size + "Clouds");
    }

    /**
     * Picks where a cloud settles, somewhere between the ground and eye level.
     *
     * @param center The center of the explosion.
     * @param offsetX How far from the center the cloud is on the X axis.
     * @param offsetZ How far from the center the cloud is on the Z axis.
     * @param blastRadius The radius of the explosion, which limits how far the ground may be.
     * @return The spot, at the height of the explosion if it was too far above the ground, or the center of the
     * explosion if the spot is buried.
     */
    private static Location findCloudCenter(Location center, double offsetX, double offsetZ, double blastRadius) {
        Location location = center.clone().add(offsetX, 0, offsetZ);
        Block block = location.getBlock();
        int reach = (int) Math.ceil(blastRadius) + 1;
        boolean isBuried = isGround(block);
        for (int i = 0; i < reach; i++) {
            Block next = block.getRelative(isBuried ? BlockFace.UP : BlockFace.DOWN);
            if (isGround(next) != isBuried) {
                // The lowest open block, which is the next one when coming up out of the ground
                int groundY = isBuried ? next.getY() : block.getY();
                location.setY(groundY + ThreadLocalRandom.current().nextDouble(MIN_CLOUD_HEIGHT, MAX_CLOUD_HEIGHT));
                return location;
            }
            block = next;
        }
        return isBuried ? center : location;
    }

    private static boolean isGround(Block block) {
        return block.getType().isSolid() || block.isLiquid();
    }
}
