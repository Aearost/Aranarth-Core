package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.abilities.airbending.spiritual.AstralProjection;
import com.projectkorra.projectkorra.BendingPlayer;
import com.projectkorra.projectkorra.Element;
import com.projectkorra.projectkorra.ability.CoreAbility;
import com.projectkorra.projectkorra.ability.ElementalAbility;
import com.projectkorra.projectkorra.ability.SpiritualAbility;
import com.projectkorra.projectkorra.attribute.AttributeModification;
import com.projectkorra.projectkorra.attribute.AttributeModifier;
import com.projectkorra.projectkorra.event.AbilityRecalculateAttributeEvent;
import io.papermc.paper.datacomponent.DataComponentTypes;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerItemMendEvent;
import org.bukkit.inventory.ItemStack;

import java.util.HashSet;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Handles the effects of Soulbound Aranarthium armor, which is paired with spiritual: Lingering curses, Night reach
 * and Soul-mended.
 */
public class SoulboundArmorUtils {

    /**
     * Order of the Night reach change among an ability's attribute modifications. Modifications that share a priority
     * replace each other, so it differs from the Kyoshi's Fans buff at the normal priority and the Scorched buffs just
     * after it.
     */
    private static final int ATTRIBUTE_PRIORITY = AttributeModification.PRIORITY_NORMAL + 2;
    /** Attributes holding how far a Spiritual ability reaches: travel, leash and target ranges and area radii. */
    private static final Set<String> REACH_ATTRIBUTES = Set.of("range", "minrange", "maxrange", "possessrange", "radius", "auraradius",
            "screamradius");

    private static final Set<UUID> wearers = new HashSet<>();
    private static NamespacedKey modificationKey;

    /**
     * Updates who is wearing Soulbound Aranarthium. An Astral Projection moves the caster's armor onto their body, so
     * a wearer stays one while their spirit is out.
     */
    public static void refreshWearers() {
        Set<UUID> current = new HashSet<>();
        for (Player player : Bukkit.getOnlinePlayers()) {
            UUID uuid = player.getUniqueId();
            if (AranarthUtils.isWearingArmorType(player, "soulbound")) {
                current.add(uuid);
            } else if (wearers.contains(uuid) && AstralProjection.isProjecting(uuid)) {
                current.add(uuid);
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
     * Provides whether the player is currently wearing a full set of Soulbound Aranarthium.
     *
     * @param player The player.
     * @return True if the player is wearing Soulbound Aranarthium.
     */
    public static boolean isWearer(Player player) {
        return wearers.contains(player.getUniqueId());
    }

    /**
     * Provides how long a negative effect from a Spiritual ability lasts, which Lingering curses multiplies when the
     * caster is a Soulbound spiritual bender. Every Spiritual ability passes its debuff durations through here.
     *
     * @param caster The player who cast the Spiritual ability.
     * @param ticks The normal duration of the effect, in ticks.
     * @return The duration of the effect, in ticks.
     */
    public static int extendCurse(Player caster, int ticks) {
        if (!hasSpiritualBoost(caster)) {
            return ticks;
        }
        return (int) Math.round(ticks * AbilityConfig.getDouble("SoulboundArmor.CurseDurationMultiplier"));
    }

    /**
     * Lengthens the reach of a Spiritual ability cast at night by a Soulbound spiritual bender as its attributes are
     * calculated at cast time. Night reach multiplies its ranges and area radii once, from the ability's base values.
     *
     * @param e The event.
     */
    public static void applyNightReach(AbilityRecalculateAttributeEvent e) {
        CoreAbility ability = e.getAbility();
        if (!(ability instanceof SpiritualAbility)) {
            return;
        }
        Player caster = ability.getPlayer();
        if (Objects.isNull(caster) || !hasSpiritualBoost(caster) || !isNight(caster.getWorld())) {
            return;
        }
        if (!(e.getOriginalValue() instanceof Number)) {
            return;
        }
        if (!REACH_ATTRIBUTES.contains(e.getAttribute().toLowerCase(Locale.ROOT))) {
            return;
        }

        if (Objects.isNull(modificationKey)) {
            modificationKey = new NamespacedKey(AranarthCore.getInstance(), "soulbound_armor");
        }
        double multiplier = AbilityConfig.getDouble("SoulboundArmor.NightRangeMultiplier");
        e.addModification(AttributeModification.of(AttributeModifier.MULTIPLICATION, multiplier, ATTRIBUTE_PRIORITY, modificationKey));
    }

    /**
     * Provides whether it is night for Night reach: ProjectKorra's night in normal worlds, and always in the End.
     *
     * @param world The world.
     * @return True if it is night in the world.
     */
    public static boolean isNight(World world) {
        return world.getEnvironment() == World.Environment.THE_END || ElementalAbility.isNight(world);
    }

    /**
     * Makes each XP point a wearer's Mending item soaks up repair more durability, with Soul-mended. Paper charges the
     * orb {@code repairAmount * xp / maxRepair} XP after the event, so the paid repair is lowered until the XP spent per
     * durability is divided by the multiplier, and the rest of the repair is done here for free. XP left over after a
     * full repair still flows on to other items and to the player as normal.
     *
     * @param e The event.
     */
    public static void applySoulMending(PlayerItemMendEvent e) {
        if (!isWearer(e.getPlayer())) {
            return;
        }
        double multiplier = AbilityConfig.getDouble("SoulboundArmor.MendingMultiplier");
        ItemStack item = e.getItem();
        Integer damage = item.getData(DataComponentTypes.DAMAGE);
        int repair = e.getRepairAmount();
        if (multiplier <= 1 || Objects.isNull(damage) || repair <= 0) {
            return;
        }

        int totalRepair = Math.min((int) Math.round(repair * multiplier), damage);
        int paidRepair = Math.min(repair, (int) Math.ceil(totalRepair / multiplier));
        // The item is a live mirror, and Paper subtracts the paid repair from its damage after the event
        item.setData(DataComponentTypes.DAMAGE, damage - (totalRepair - paidRepair));
        e.setRepairAmount(paidRepair);
    }

    /**
     * Provides whether the player gets the Soulbound Spiritual boosts: a spiritual bender wearing the set, outside the
     * Arena so fights there stay even.
     */
    private static boolean hasSpiritualBoost(Player player) {
        return isWearer(player) && !player.getWorld().getName().startsWith("arena") && canUseSpiritual(player);
    }

    /**
     * Provides whether the player can currently use spiritual, temporary sub-elements included.
     */
    private static boolean canUseSpiritual(Player player) {
        BendingPlayer bendingPlayer = BendingPlayer.getBendingPlayer(player);
        return Objects.nonNull(bendingPlayer) && bendingPlayer.hasSubElement(Element.SPIRITUAL);
    }
}
