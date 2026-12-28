package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.objects.Dominion;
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
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.damage.DamageType;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Hoglin;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.PiglinAbstract;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityCombustEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.HashSet;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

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
    /** Nether mobs, which a wearer's melee hits never set on fire. */
    private static final Set<EntityType> NETHER_MOBS = Set.of(
            EntityType.BLAZE,
            EntityType.GHAST,
            EntityType.MAGMA_CUBE,
            EntityType.WITHER_SKELETON,
            EntityType.ZOMBIFIED_PIGLIN,
            EntityType.PIGLIN,
            EntityType.PIGLIN_BRUTE,
            EntityType.HOGLIN,
            EntityType.ZOGLIN,
            EntityType.STRIDER
    );

    private static final Set<UUID> wearers = new HashSet<>();
    private static NamespacedKey modificationKey;

    /**
     * Updates who is wearing Scorched Aranarthium.
     */
    public static void refreshWearers() {
        Set<UUID> current = AranarthiumUtils.findWearers("scorched");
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
     * Applies the Scorched set effects: Fire Resistance, Resistance and Health Boost, plus Speed and Strength in the
     * Nether.
     *
     * @param player The wearer.
     */
    public static void applySetEffects(Player player) {
        player.addPotionEffect(new PotionEffect(PotionEffectType.FIRE_RESISTANCE, 320, 0));
        player.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 320, 0));
        player.addPotionEffect(new PotionEffect(PotionEffectType.HEALTH_BOOST, 320, 4));
        if (player.getWorld().getName().endsWith("_nether")) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 320, 2));
            player.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 320, 1));
        }
    }

    /**
     * Shows flames and rising smoke around a wearer in the Nether, with an occasional crackle for the wearer.
     *
     * @param player The player.
     */
    public static void playAmbience(Player player) {
        if (!isWearer(player) || !player.getWorld().getName().endsWith("_nether")) {
            return;
        }

        Location location = player.getLocation();
        AranarthiumUtils.spawn(player, Particle.FLAME, location, 3, 0.3, 0.15, 0.3, 0.02, null);
        AranarthiumUtils.spawn(player, Particle.SMOKE, location.clone().add(0, 0.6, 0), 1, 0.25, 0.3, 0.25, 0.01, null);
        if (ThreadLocalRandom.current().nextInt(20) == 0) {
            AranarthiumUtils.playWearerSound(player, location, Sound.BLOCK_FIRE_AMBIENT, 0.3f, 1.0f);
        }
    }

    /**
     * Keeps a wearer from ever catching fire.
     *
     * @param e The event.
     */
    public static void preventCombust(EntityCombustEvent e) {
        if (e.getEntity() instanceof Player player && isWearer(player)) {
            e.setCancelled(true);
            player.setFireTicks(0);
        }
    }

    /**
     * Stops Piglins and Hoglins from targeting a wearer.
     *
     * @param e The event.
     */
    public static void preventPiglinTarget(EntityTargetEvent e) {
        if (!(e.getEntity() instanceof PiglinAbstract) && !(e.getEntity() instanceof Hoglin)) {
            return;
        }
        if (e.getTarget() instanceof Player player && isWearer(player)) {
            e.setCancelled(true);
        }
    }

    /**
     * Sets whatever a wearer hits in melee on fire, longer with Fire Aspect or Flame. Nether mobs never burn, and
     * players of the same, an allied or a truced Dominion are spared.
     *
     * @param e The event.
     * @param attacker The wearer.
     * @return True if the hit was on a spared Dominion player or an armor stand, which skips the rest of the hit's
     * bonuses too.
     */
    public static boolean applyFireStrike(EntityDamageEvent e, Player attacker) {
        if (e.getDamageSource().getDamageType() != DamageType.PLAYER_ATTACK) {
            return false;
        }
        Entity entity = e.getEntity();
        // Bypass fire ticks when in the same or allied/truced Dominion
        if (entity instanceof Player target) {
            Dominion targetDominion = DominionUtils.getPlayerDominion(target.getUniqueId());
            if (Objects.nonNull(targetDominion)) {
                Dominion attackerDominion = DominionUtils.getPlayerDominion(attacker.getUniqueId());
                if (Objects.nonNull(attackerDominion)) {
                    if (targetDominion.isSameDominion(attackerDominion)
                            || targetDominion.isAllied(attackerDominion)
                            || targetDominion.isTruced(attackerDominion)) {
                        return true;
                    }
                }
            }
        }
        if (entity instanceof ArmorStand) {
            return true;
        }

        // Applies fire ticks for any source of melee damage (skip nether mobs)
        if (NETHER_MOBS.contains(entity.getType())) {
            return false;
        }
        entity.setFireTicks(60);
        AranarthiumUtils.playWearerSound(attacker, attacker.getLocation(), Sound.ITEM_FLINTANDSTEEL_USE, 0.5f, 1.0f);
        ItemStack weapon = attacker.getInventory().getItemInMainHand();
        if (weapon.containsEnchantment(Enchantment.FIRE_ASPECT)) {
            // 140 ticks at Fire Aspect I, plus 100 per level above it so over-leveled swords keep scaling
            int fireAspectLevel = weapon.getEnchantmentLevel(Enchantment.FIRE_ASPECT);
            entity.setFireTicks(140 + 100 * (fireAspectLevel - 1));
        } else if (weapon.containsEnchantment(Enchantment.FLAME)) {
            entity.setFireTicks(160);
        }
        return false;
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

    /**
     * Provides whether an attribute holds the radius of a Combustion blast, for entities or blocks.
     *
     * @param attribute The name of the attribute.
     * @return True if the attribute is a blast radius.
     */
    public static boolean isBlastRadiusAttribute(String attribute) {
        return BLAST_RADIUS_ATTRIBUTES.contains(attribute.toLowerCase(Locale.ROOT));
    }

    /**
     * Provides how much longer the smoke left by a Combustion explosion lingers with Thick smoke. Abilities that hold
     * the lifespan as an attribute get the bonus on their own instead.
     *
     * @param caster The player who cast the Combustion ability.
     * @return The bonus in milliseconds, or 0 if the caster has none.
     */
    public static long getThickSmokeBonus(Player caster) {
        return hasCombustionBoost(caster) && isInNether(caster) ? AbilityConfig.getLong("ScorchedArmor.ThickSmokeBonus") : 0;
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
        return isWearer(player) && !AranarthiumUtils.isInArena(player) && AranarthiumUtils.hasSubElement(player, Element.COMBUSTION);
    }
}
