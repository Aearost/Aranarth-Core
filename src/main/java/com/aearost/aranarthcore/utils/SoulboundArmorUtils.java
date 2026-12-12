package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.abilities.airbending.spiritual.AstralProjection;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.projectkorra.projectkorra.Element;
import com.projectkorra.projectkorra.ability.CoreAbility;
import com.projectkorra.projectkorra.ability.ElementalAbility;
import com.projectkorra.projectkorra.ability.SpiritualAbility;
import com.projectkorra.projectkorra.attribute.AttributeModification;
import com.projectkorra.projectkorra.attribute.AttributeModifier;
import com.projectkorra.projectkorra.event.AbilityRecalculateAttributeEvent;
import io.papermc.paper.datacomponent.DataComponentTypes;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ExperienceOrb;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerItemMendEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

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
        Set<UUID> current = AranarthiumUtils.findWearers("soulbound");
        for (UUID uuid : wearers) {
            if (!current.contains(uuid) && Objects.nonNull(Bukkit.getPlayer(uuid)) && AstralProjection.isProjecting(uuid)) {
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
     * Applies the Soulbound set effect: Health Boost.
     *
     * @param player The wearer.
     */
    public static void applySetEffects(Player player) {
        player.addPotionEffect(new PotionEffect(PotionEffectType.HEALTH_BOOST, 320, 4));
    }

    /**
     * Pulls nearby XP orbs towards players wearing a full set of Soulbound Aranarthium armor. The armor itself is
     * checked, so an Astral Projection's spirit never pulls orbs.
     */
    public static void pullExperienceOrbs() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.isDead() || player.getGameMode() == GameMode.SPECTATOR) {
                continue;
            }
            if (!AranarthiumUtils.isWearingArmorType(player, "soulbound")) {
                continue;
            }

            Location target = player.getLocation().add(0, 0.5, 0);
            for (Entity entity : player.getNearbyEntities(5, 5, 5)) {
                if (!(entity instanceof ExperienceOrb orb) || !orb.isValid()) {
                    continue;
                }
                double distance = orb.getLocation().distance(target);
                if (distance > 6 || distance < 1) {
                    continue;
                }
                // Prevents pulling orbs through walls
                if (!player.hasLineOfSight(orb)) {
                    continue;
                }
                orb.setVelocity(target.toVector().subtract(orb.getLocation().toVector()).normalize().multiply(0.8));
            }
        }
    }

    /**
     * Keeps a wearer's inventory and experience when they die outside the Arena and creative worlds, storing their
     * level so it can be given back on respawn.
     *
     * @param e The event.
     * @param aranarthPlayer The player who died.
     */
    public static void keepInventoryOnDeath(PlayerDeathEvent e, AranarthPlayer aranarthPlayer) {
        Player player = e.getEntity();
        if (!AranarthiumUtils.isWearingArmorType(player, "soulbound")) {
            return;
        }

        e.setKeepInventory(true);
        e.getDrops().clear();
        e.setDroppedExp(0);
        aranarthPlayer.setLevelBeforeDeath(player.getLevel());
        aranarthPlayer.setExpBeforeDeath(player.getExp());
    }

    /**
     * Gives a respawning wearer back their level and experience a tick later, releases armor with the Curse of
     * Binding, and gives them a burst of Regeneration.
     *
     * @param player The player who respawned.
     */
    public static void restoreOnRespawn(Player player) {
        if (!AranarthiumUtils.isWearingArmorType(player, "soulbound")) {
            return;
        }

        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
        int level = aranarthPlayer.getLevelBeforeDeath();
        float exp = aranarthPlayer.getExpBeforeDeath();
        Bukkit.getScheduler().runTaskLater(AranarthCore.getInstance(), () -> {
            if (!player.isOnline()) {
                return;
            }
            // Soulbound keeps the armor equipped, but the Curse of Binding must still release on death
            if (AranarthUtils.releaseBindingCurseArmor(player)) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "access.curse_binding_released")));
            }
            player.setLevel(level);
            player.setExp(exp);
            player.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 220, 4));
            Location spawnLocation = player.getLocation();
            AranarthiumUtils.playWearerSound(player, spawnLocation, Sound.ITEM_TOTEM_USE, 0.9f, 1.0f);
            AranarthiumUtils.playWearerSound(player, spawnLocation, Sound.ENTITY_ENDERMAN_TELEPORT, 0.7f, 0.6f);
        }, 1L);
        aranarthPlayer.setLevelBeforeDeath(0);
        aranarthPlayer.setExpBeforeDeath(0);
        AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
    }

    /**
     * Plays a ghostly teleport sound to a wearer at their destination a tick after they teleport.
     *
     * @param e The event.
     */
    public static void playTeleportSound(PlayerTeleportEvent e) {
        if (e.getCause() == PlayerTeleportEvent.TeleportCause.SPECTATE || e.getCause() == PlayerTeleportEvent.TeleportCause.DISMOUNT) {
            return;
        }
        Player player = e.getPlayer();
        // The armor itself, as a projecting spirit is still counted as a wearer
        if (!AranarthiumUtils.isWearingArmorType(player, "soulbound")) {
            return;
        }

        Location destination = e.getTo();
        Bukkit.getScheduler().runTaskLater(AranarthCore.getInstance(), () -> {
            if (player.isOnline()) {
                AranarthiumUtils.playWearerSound(player, destination, Sound.ENTITY_ENDERMAN_TELEPORT, 0.7f, 0.6f);
                AranarthiumUtils.playWearerSound(player, destination, Sound.ENTITY_VEX_AMBIENT, 0.25f, 0.5f);
            }
        }, 1L);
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
        return isWearer(player) && !AranarthiumUtils.isInArena(player) && AranarthiumUtils.hasSubElement(player, Element.SPIRITUAL);
    }
}
