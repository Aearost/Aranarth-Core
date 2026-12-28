package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.enums.RankBoost;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.google.gson.JsonObject;
import com.projectkorra.projectkorra.ability.Ability;
import com.projectkorra.projectkorra.ability.CoreAbility;
import com.projectkorra.projectkorra.ability.PassiveAbility;
import com.projectkorra.projectkorra.attribute.Attribute;
import com.projectkorra.projectkorra.attribute.AttributeModification;
import com.projectkorra.projectkorra.attribute.AttributeModifier;
import com.projectkorra.projectkorra.event.AbilityDamageEntityEvent;
import com.projectkorra.projectkorra.event.AbilityRecalculateAttributeEvent;
import com.projectkorra.projectkorra.event.PlayerCooldownChangeEvent;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/**
 * Provides the scaling of bending damage and stats by the caster's rank, and the player's choice of which bonuses to use.
 */
public class RankBoostUtils {

    /** Bending damage multiplier per rank, from Peasant (rank 0) to Emperor (rank 8). */
    private static final double[] DAMAGE_MULTIPLIERS = {1.0, 1.05, 1.15, 1.3, 1.5, 1.75, 2.0, 2.25, 2.5};
    /** The rank whose stats are the configured values, which is Count. */
    private static final int BASELINE_RANK = 4;
    /** How far the stats of Peasant and Emperor are from the configured values, as a fraction. */
    private static final double MAX_STAT_CHANGE = 0.25;
    /**
     * Order of the rank scaling among an ability's attribute modifications: after the world overrides, before all others.
     * Modifications that share a priority replace each other, so no other modification may use this one.
     */
    private static final int ATTRIBUTE_PRIORITY = AttributeModification.PRIORITY_NORMAL - 100;
    /** The cooldown of changing element, which is not an ability and has its own values per rank. */
    private static final String CHOOSE_ELEMENT_COOLDOWN = "ChooseElement";
    /** Attributes named as a duration where a longer time only makes the ability slower to use, such as a warm-up. */
    private static final Set<String> CHARGE_TIME_ATTRIBUTES = Set.of("chargetime", "chargeduration", "warmup", "cookduration");
    /** Attributes named as a duration that hold how long an animation takes to travel, which is neither a bonus nor a charge. */
    private static final Set<String> TRAVEL_TIME_ATTRIBUTES = Set.of("spreadduration", "fullextendduration");
    /** The attribute holding how far away a source can be picked. */
    private static final String SELECT_RANGE_ATTRIBUTE = Attribute.SELECT_RANGE.toLowerCase(Locale.ROOT);

    private static NamespacedKey modificationKey;

    /**
     * Provides the multiplier that the player's rank applies to a group of stats. A boost that is turned off only loses
     * its bonus, so the reduced stats of the ranks below Count can not be avoided.
     *
     * @param player The player.
     * @param boost The group of stats.
     * @return The multiplier, 1 if the player has no data.
     */
    public static double getMultiplier(Player player, RankBoost boost) {
        AranarthPlayer aranarthPlayer = AranarthUtils.getAranarthPlayers().get(player.getUniqueId());
        if (Objects.isNull(aranarthPlayer)) {
            return 1.0;
        }

        double multiplier = getRankMultiplier(aranarthPlayer.getRank(), boost);
        if (!aranarthPlayer.isRankBoostDisabled(boost)) {
            return multiplier;
        }
        return boost.isLowerBetter() ? Math.max(1.0, multiplier) : Math.min(1.0, multiplier);
    }

    /**
     * Provides the multiplier that a rank applies to a group of stats while its boost is turned on. Damage goes from 1x at
     * Peasant to 2.5x at Emperor, and every other stat from 25% worse at Peasant to 25% better at Emperor.
     *
     * @param rank The rank, from 0 to 8.
     * @param boost The group of stats.
     * @return The multiplier.
     */
    public static double getRankMultiplier(int rank, RankBoost boost) {
        int clampedRank = Math.clamp(rank, 0, DAMAGE_MULTIPLIERS.length - 1);
        if (boost == RankBoost.DAMAGE) {
            return DAMAGE_MULTIPLIERS[clampedRank];
        }

        double change = MAX_STAT_CHANGE * (clampedRank - BASELINE_RANK) / BASELINE_RANK;
        return boost.isLowerBetter() ? 1.0 - change : 1.0 + change;
    }

    /**
     * Formats a multiplier with at most two decimals, such as 0.75 or 1.
     *
     * @param multiplier The multiplier.
     * @return The formatted multiplier.
     */
    public static String formatMultiplier(double multiplier) {
        return BigDecimal.valueOf(multiplier).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }

    /**
     * Scales the damage of an ability by its caster's rank, everywhere but in the arena.
     *
     * @param e The event.
     */
    public static void applyDamageBoost(AbilityDamageEntityEvent e) {
        if (e.getEntity().getWorld().getName().equalsIgnoreCase("arena")) {
            return;
        }
        Player player = e.getAbility().getPlayer();
        if (Objects.isNull(player)) {
            return;
        }

        double multiplier = getMultiplier(player, RankBoost.DAMAGE);
        if (multiplier != 1.0) {
            e.setDamage(e.getDamage() * multiplier);
        }
    }

    /**
     * Scales an ability's range, radius, speed, duration, charge time or knockback by its caster's rank in the Survival
     * worlds. Permanent passives are left alone, as their attributes are only calculated once when the player joins.
     *
     * @param e The event.
     */
    public static void applyAttributeBoost(AbilityRecalculateAttributeEvent e) {
        CoreAbility ability = e.getAbility();
        Player player = ability.getPlayer();
        if (Objects.isNull(player) || !AranarthUtils.isSurvivalWorld(player.getWorld().getName())) {
            return;
        }
        if (ability instanceof PassiveAbility passive && passive.isInstantiable()) {
            return;
        }
        // Zero and below mean that the stat is unused or unlimited
        if (!(e.getOriginalValue() instanceof Number original) || original.doubleValue() <= 0) {
            return;
        }
        RankBoost boost = getAttributeBoost(ability, e.getAttribute(), original);
        if (Objects.isNull(boost)) {
            return;
        }
        double multiplier = getMultiplier(player, boost);
        if (multiplier == 1.0) {
            return;
        }

        if (original instanceof Integer) {
            // ProjectKorra cuts off the decimals of whole numbers, which would turn a radius of 1 into 0. The fraction
            // added on top keeps the rounded value from being cut off to the number below it
            long rounded = Math.max(1, Math.round(original.intValue() * multiplier));
            multiplier = (rounded + 0.001) / original.intValue();
        }
        if (Objects.isNull(modificationKey)) {
            modificationKey = new NamespacedKey(AranarthCore.getInstance(), "rank_boost");
        }
        e.addModification(AttributeModification.of(AttributeModifier.MULTIPLICATION, multiplier, ATTRIBUTE_PRIORITY, modificationKey));
    }

    /**
     * Provides the group of stats that an attribute belongs to. Damage and cooldowns are scaled as they are dealt and
     * added instead, since many abilities add their cooldown before their attributes are calculated.
     */
    private static RankBoost getAttributeBoost(CoreAbility ability, String attributeName, Number original) {
        String attribute = attributeName.toLowerCase(Locale.ROOT);
        // LifeRip takes effect once its cast ends, unlike the other abilities with a cast duration
        boolean isLifeRipCast = attribute.equals("castduration") && ability.getName().equals("LifeRip");
        if (isLifeRipCast || CHARGE_TIME_ATTRIBUTES.contains(attribute)) {
            return RankBoost.CHARGE_TIME;
        }
        if (attribute.endsWith("duration")) {
            return TRAVEL_TIME_ATTRIBUTES.contains(attribute) ? null : RankBoost.DURATION;
        }
        if (attribute.endsWith("range")) {
            // Addon abilities may pick their source before their attributes are calculated, so a reduced range would drop
            // a source right after it was picked
            boolean isAddonSourceRange = attribute.equals(SELECT_RANGE_ATTRIBUTE) && !isAranarthCoreAbility(ability);
            return isAddonSourceRange ? null : RankBoost.RANGE;
        }
        // The collision radius is the hitbox of a projectile rather than a visible area
        if (attribute.endsWith("radius")) {
            return attribute.endsWith("collisionradius") ? null : RankBoost.RADIUS;
        }
        // Speeds that are whole numbers are potion levels or intervals
        if (attribute.endsWith("speed")) {
            return original instanceof Double || original instanceof Float ? RankBoost.SPEED : null;
        }
        if (attribute.startsWith("knockback") || attribute.equals("knockup")) {
            return RankBoost.KNOCKBACK;
        }
        return null;
    }

    /**
     * Provides whether the ability comes from AranarthCore rather than ProjectKorra or an addon plugin.
     *
     * @param ability The ability.
     * @return True if the ability is one of AranarthCore's.
     */
    public static boolean isAranarthCoreAbility(Ability ability) {
        return ability.getClass().getPackageName().startsWith(AranarthCore.class.getPackageName());
    }

    /**
     * Scales a cooldown by the player's rank as it is added in the Survival worlds.
     *
     * @param e The event.
     */
    public static void applyCooldownBoost(PlayerCooldownChangeEvent e) {
        if (e.getResult() != PlayerCooldownChangeEvent.Result.ADDED || e.getAbility().equals(CHOOSE_ELEMENT_COOLDOWN)) {
            return;
        }
        if (!(e.getPlayer() instanceof Player player) || !AranarthUtils.isSurvivalWorld(player.getWorld().getName())) {
            return;
        }

        e.setCooldown(Math.round(e.getCooldown() * getMultiplier(player, RankBoost.COOLDOWN)));
    }

    /**
     * Turns every rank boost on or off for the player.
     *
     * @param aranarthPlayer The player's data.
     * @param disabled True to turn every boost off.
     */
    public static void setAllDisabled(AranarthPlayer aranarthPlayer, boolean disabled) {
        for (RankBoost boost : RankBoost.values()) {
            aranarthPlayer.setRankBoostDisabled(boost, disabled);
        }
    }

    /**
     * Writes the rank boosts that the player turned off into their toggle JSON.
     *
     * @param obj The toggle JSON.
     * @param aranarthPlayer The player's data.
     */
    public static void writeToJson(JsonObject obj, AranarthPlayer aranarthPlayer) {
        StringBuilder disabledBoosts = new StringBuilder();
        for (RankBoost boost : RankBoost.values()) {
            if (aranarthPlayer.isRankBoostDisabled(boost)) {
                disabledBoosts.append(disabledBoosts.isEmpty() ? "" : ",").append(boost.getId());
            }
        }
        obj.addProperty("disabledRankBoosts", disabledBoosts.toString());
    }

    /**
     * Reads the rank boosts that the player turned off from their toggle JSON.
     *
     * @param obj The toggle JSON.
     * @param aranarthPlayer The player's data.
     */
    public static void readFromJson(JsonObject obj, AranarthPlayer aranarthPlayer) {
        if (!obj.has("disabledRankBoosts")) {
            return;
        }

        setAllDisabled(aranarthPlayer, false);
        for (String id : obj.get("disabledRankBoosts").getAsString().split(",")) {
            RankBoost boost = RankBoost.fromId(id);
            if (Objects.nonNull(boost)) {
                aranarthPlayer.setRankBoostDisabled(boost, true);
            }
        }
    }
}
