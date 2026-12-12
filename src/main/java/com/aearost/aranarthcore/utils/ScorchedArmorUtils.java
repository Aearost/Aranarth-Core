package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.projectkorra.projectkorra.BendingPlayer;
import com.projectkorra.projectkorra.Element;
import com.projectkorra.projectkorra.ability.Ability;
import com.projectkorra.projectkorra.ability.CombustionAbility;
import com.projectkorra.projectkorra.ability.CoreAbility;
import com.projectkorra.projectkorra.attribute.Attribute;
import com.projectkorra.projectkorra.attribute.AttributeModification;
import com.projectkorra.projectkorra.attribute.AttributeModifier;
import com.projectkorra.projectkorra.event.AbilityDamageEntityEvent;
import com.projectkorra.projectkorra.event.AbilityEndEvent;
import com.projectkorra.projectkorra.event.AbilityRecalculateAttributeEvent;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

import java.util.HashSet;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Handles the effects of Scorched Aranarthium armor, which is paired with combustion: Burning sources, Blast-proof,
 * Nether pressure, Thick smoke and Smoke-born.
 */
public class ScorchedArmorUtils {

    /**
     * Order of the Nether pressure and Thick smoke changes among an ability's attribute modifications. Modifications
     * that share a priority replace each other, so it differs from the Kyoshi's Fans buff at the normal priority.
     */
    private static final int ATTRIBUTE_PRIORITY = AttributeModification.PRIORITY_NORMAL + 1;
    /** Attributes holding how far a Combustion ability travels. */
    private static final Set<String> RANGE_ATTRIBUTES = Set.of(Attribute.RANGE.toLowerCase(Locale.ROOT));
    /** Attributes holding how fast a Combustion ability's projectile, smoke or flight travels. */
    private static final Set<String> SPEED_ATTRIBUTES = Set.of(Attribute.SPEED.toLowerCase(Locale.ROOT), "smokespeed", "flightspeed");
    /** Attributes holding the main damage of a Combustion ability. */
    private static final Set<String> DAMAGE_ATTRIBUTES = Set.of(Attribute.DAMAGE.toLowerCase(Locale.ROOT));
    /** Attributes holding the radius of a Combustion blast, for entities and blocks alike. */
    private static final Set<String> BLAST_RADIUS_ATTRIBUTES = Set.of("aoeradius", "blockdamageradius", "damageradius", "explosionradius", "power",
            "radius");
    /** Attributes holding how long a Combustion smoke cloud lingers, in milliseconds. */
    private static final Set<String> SMOKE_LIFESPAN_ATTRIBUTES = Set.of("pufflifespan");

    private static final Set<UUID> wearers = new HashSet<>();
    private static NamespacedKey modificationKey;

    /**
     * Updates who is wearing Scorched Aranarthium.
     */
    public static void refreshWearers() {
        Set<UUID> current = new HashSet<>();
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (AranarthUtils.isWearingArmorType(player, "scorched")) {
                current.add(player.getUniqueId());
            }
        }

        wearers.retainAll(current);
        wearers.addAll(current);
    }

    /**
     * Forgets every wearer, used when the plugin is disabled.
     */
    public static void disable() {
        wearers.clear();
    }

    /**
     * Provides whether the player is currently wearing a full set of Scorched Aranarthium.
     *
     * @param player The player.
     * @return True if the player is wearing Scorched Aranarthium.
     */
    public static boolean isWearer(Player player) {
        return wearers.contains(player.getUniqueId());
    }

    /**
     * Provides whether the player is in a Nether world, the same check as the set's Nether potion effects.
     *
     * @param player The player.
     * @return True if the player is in the Nether.
     */
    public static boolean isInNether(Player player) {
        return player.getWorld().getName().endsWith("_nether");
    }

    /**
     * Finds the burning entity nearest to a Scorched combustion bender, which Burning sources lets their Combustion
     * abilities use as a fire source. The caster never counts as their own source, and armor stands are skipped.
     *
     * @param caster The player casting the Combustion ability.
     * @param radius How far the source may be, in blocks.
     * @return The nearest burning entity, or null if the caster cannot use Burning sources or none is in range.
     */
    public static LivingEntity findBurningSource(Player caster, double radius) {
        if (!hasCombustionBoost(caster)) {
            return null;
        }

        double nearestDistanceSquared = radius * radius;
        LivingEntity nearest = null;
        for (Entity entity : caster.getWorld().getNearbyEntities(caster.getLocation(), radius, radius, radius)) {
            if (!(entity instanceof LivingEntity living) || living.equals(caster) || living instanceof ArmorStand) {
                continue;
            }
            if (living.getFireTicks() <= 0 || living.isDead()) {
                continue;
            }

            double distanceSquared = living.getLocation().distanceSquared(caster.getLocation());
            if (distanceSquared <= nearestDistanceSquared) {
                nearestDistanceSquared = distanceSquared;
                nearest = living;
            }
        }
        return nearest;
    }

    /**
     * Provides whether a burning entity is close enough to a Scorched combustion bender to act as their fire source.
     *
     * @param caster The player casting the Combustion ability.
     * @param radius How far the source may be, in blocks.
     * @return True if a burning entity counts as a source.
     */
    public static boolean hasBurningSource(Player caster, double radius) {
        return Objects.nonNull(findBurningSource(caster, radius));
    }

    /**
     * Provides whether the caster's own Combustion blasts and misfires never hurt them, with Blast-proof.
     *
     * @param caster The player who cast the Combustion ability.
     * @return True if the caster is blast-proof.
     */
    public static boolean isBlastProof(Player caster) {
        return hasCombustionBoost(caster);
    }

    /**
     * Cancels the damage a blast-proof caster's own Combustion ability deals to them through ProjectKorra, like the
     * blast of an addon's Combustion. Blasts of other Combustion benders still hurt them.
     *
     * @param e The event.
     */
    public static void applyBlastProof(AbilityDamageEntityEvent e) {
        if (isOwnCombustionOnBlastProof(e.getAbility()) && e.getEntity().equals(e.getAbility().getPlayer())) {
            e.setCancelled(true);
        }
    }

    /**
     * Puts out a blast-proof caster when their own Combustion ability ends, as a blast can set its caster alight
     * directly, without an ignite event or a damage event.
     *
     * @param e The event.
     */
    public static void extinguishBlastProofCaster(AbilityEndEvent e) {
        if (isOwnCombustionOnBlastProof(e.getAbility())) {
            e.getAbility().getPlayer().setFireTicks(0);
        }
    }

    /**
     * Provides whether the ability is a Combustion ability cast by a blast-proof player.
     */
    private static boolean isOwnCombustionOnBlastProof(Ability ability) {
        if (!(ability instanceof CombustionAbility)) {
            return false;
        }
        Player caster = ability.getPlayer();
        return Objects.nonNull(caster) && isBlastProof(caster);
    }

    /**
     * Strengthens a Combustion ability cast by a Scorched combustion bender in the Nether as its attributes are
     * calculated at cast time. Nether pressure adds to its blast radius and multiplies its range, speed and damage,
     * and Thick smoke adds to how long its smoke clouds linger. The damage is the ability's base damage, so the rank,
     * Chi and world multipliers all multiply on top of it when it lands.
     *
     * @param e The event.
     */
    public static void applyNetherPressure(AbilityRecalculateAttributeEvent e) {
        CoreAbility ability = e.getAbility();
        if (!(ability instanceof CombustionAbility)) {
            return;
        }
        Player caster = ability.getPlayer();
        if (Objects.isNull(caster) || !hasCombustionBoost(caster) || !isInNether(caster)) {
            return;
        }
        if (!(e.getOriginalValue() instanceof Number)) {
            return;
        }

        String attribute = e.getAttribute().toLowerCase(Locale.ROOT);
        if (RANGE_ATTRIBUTES.contains(attribute)) {
            addModification(e, AttributeModifier.MULTIPLICATION, AbilityConfig.getDouble("ScorchedArmor.NetherRangeMultiplier"));
        } else if (SPEED_ATTRIBUTES.contains(attribute)) {
            addModification(e, AttributeModifier.MULTIPLICATION, AbilityConfig.getDouble("ScorchedArmor.NetherSpeedMultiplier"));
        } else if (DAMAGE_ATTRIBUTES.contains(attribute)) {
            addModification(e, AttributeModifier.MULTIPLICATION, AbilityConfig.getDouble("ScorchedArmor.NetherDamageMultiplier"));
        } else if (BLAST_RADIUS_ATTRIBUTES.contains(attribute)) {
            addModification(e, AttributeModifier.ADDITION, AbilityConfig.getDouble("ScorchedArmor.NetherBlastRadiusBonus"));
        } else if (SMOKE_LIFESPAN_ATTRIBUTES.contains(attribute)) {
            addModification(e, AttributeModifier.ADDITION, AbilityConfig.getLong("ScorchedArmor.ThickSmokeBonus"));
        }
    }

    private static void addModification(AbilityRecalculateAttributeEvent e, AttributeModifier modifier, Number value) {
        if (Objects.isNull(modificationKey)) {
            modificationKey = new NamespacedKey(AranarthCore.getInstance(), "scorched_armor");
        }
        e.addModification(AttributeModification.of(modifier, value, ATTRIBUTE_PRIORITY, modificationKey));
    }

    /**
     * Provides whether Smoke-born keeps smoke clouds from blinding or nauseating the entity: any wearer in the Nether,
     * bender or not, against any Combustion smoke including their own.
     *
     * @param entity The entity in the smoke.
     * @return True if the smoke may not blind or nauseate the entity.
     */
    public static boolean isSmokeImmune(LivingEntity entity) {
        return entity instanceof Player player && isWearer(player) && isInNether(player);
    }

    /**
     * Provides whether the player gets the Scorched Combustion boosts: a combustion bender wearing the set, outside
     * the Arena so fights there stay even.
     */
    private static boolean hasCombustionBoost(Player player) {
        return isWearer(player) && !player.getWorld().getName().startsWith("arena") && canCombust(player);
    }

    /**
     * Provides whether the player can currently use combustion, temporary sub-elements included.
     */
    private static boolean canCombust(Player player) {
        BendingPlayer bendingPlayer = BendingPlayer.getBendingPlayer(player);
        return Objects.nonNull(bendingPlayer) && bendingPlayer.hasSubElement(Element.COMBUSTION);
    }
}
