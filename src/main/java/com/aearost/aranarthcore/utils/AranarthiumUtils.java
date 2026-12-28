package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.projectkorra.projectkorra.BendingPlayer;
import com.projectkorra.projectkorra.Element;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffectType;

import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import static com.aearost.aranarthcore.objects.CustomKeys.ARMOR_TYPE;

/**
 * Provides the logic shared by every Aranarthium set: piece and set detection, wearer tracking, the Arena and
 * sub-element gates, set effects, scale, and the particle and sound cues that follow each viewer's settings.
 */
public class AranarthiumUtils {

    /** The scale of anything whose size is not changed by an Aranarthium set. */
    public static final double NORMAL_SCALE = 1.0;
    /** Same reach as World#spawnParticle. */
    private static final double VIEW_RANGE = 32;
    /** Distance a sound at volume 1 can be heard from, like vanilla. */
    private static final double HEARING_RANGE = 16;

    /**
     * Updates the wearers of every set, in a fixed order on the same tick.
     */
    public static void refreshWearers() {
        EchoArmorUtils.refreshWearers();
        AquaticArmorUtils.refreshWearers();
        ArdentArmorUtils.refreshWearers();
        DwarvenArmorUtils.refreshWearers();
        ElvenArmorUtils.refreshWearers();
        FaeArmorUtils.refreshWearers();
        ScorchedArmorUtils.refreshWearers();
        SoulboundArmorUtils.refreshWearers();
    }

    /**
     * Provides every online player currently wearing a full set of the given type.
     *
     * @param type The set type, such as {@code "aquatic"}.
     * @return The UUIDs of the wearers.
     */
    public static Set<UUID> findWearers(String type) {
        Set<UUID> current = new HashSet<>();
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (isWearingArmorType(player, type)) {
                current.add(player.getUniqueId());
            }
        }
        return current;
    }

    /**
     * Verifies if the input armor type is fully equipped by the player. A worn Blue Spirit Mask counts as the helmet of
     * every set while its powers apply.
     *
     * @param player The player being verified.
     * @param type The armor type to be verified.
     * @return True if the specified type is fully equipped.
     */
    public static boolean isWearingArmorType(Player player, String type) {
        PlayerInventory inventory = player.getInventory();
        ItemStack helmet = inventory.getHelmet();
        boolean isHelmetOfSet = type.equals(getPieceType(helmet)) || MaskRelicUtils.isWearer(player);
        return isHelmetOfSet && type.equals(getPieceType(inventory.getChestplate()))
                && type.equals(getPieceType(inventory.getLeggings()))
                && type.equals(getPieceType(inventory.getBoots()));
    }

    /**
     * Provides the full Aranarthium set the player is wearing.
     *
     * @param player The player.
     * @return The set type (e.g. "scorched"), or null if the player is not wearing a full set.
     */
    public static String getWornSet(Player player) {
        String chestType = getPieceType(player.getInventory().getChestplate());
        if (Objects.isNull(chestType) || !isWearingArmorType(player, chestType)) {
            return null;
        }
        return chestType;
    }

    /**
     * Provides the full Aranarthium set in the equipment of an entity such as an armor stand, where all 4 pieces have to
     * be worn.
     *
     * @param equipment The equipment.
     * @return The set type (e.g. "scorched"), or null if it is not a full set.
     */
    public static String getFullSet(EntityEquipment equipment) {
        String type = getPieceType(equipment.getChestplate());
        if (Objects.isNull(type) || !type.equals(getPieceType(equipment.getHelmet()))
                || !type.equals(getPieceType(equipment.getLeggings()))
                || !type.equals(getPieceType(equipment.getBoots()))) {
            return null;
        }
        return type;
    }

    /**
     * Provides the scale a full Aranarthium set gives its wearer.
     *
     * @param set The set type, or null for no full set.
     * @return The scale, which is {@link #NORMAL_SCALE} if the set does not change the wearer's size.
     */
    public static double getSetScale(String set) {
        if (Objects.isNull(set)) {
            return NORMAL_SCALE;
        }
        return switch (set) {
            case "dwarven" -> 0.75;
            case "elven" -> 1.25;
            case "fae" -> 0.25;
            default -> NORMAL_SCALE;
        };
    }

    /**
     * Provides which Aranarthium set a single armor piece belongs to.
     *
     * @param item The armor piece.
     * @return The set id (e.g. "scorched"), or null if it isn't Aranarthium armor.
     */
    public static String getPieceType(ItemStack item) {
        if (Objects.isNull(item) || !item.hasItemMeta()) {
            return null;
        }
        ItemMeta meta = item.getItemMeta();
        return meta.getPersistentDataContainer().get(ARMOR_TYPE, PersistentDataType.STRING);
    }

    /**
     * Provides whether the player is in the Arena, where the Aranarthium bending boosts never apply so fights there
     * stay even.
     *
     * @param player The player.
     * @return True if the player is in an Arena world.
     */
    public static boolean isInArena(Player player) {
        return player.getWorld().getName().startsWith("arena");
    }

    /**
     * Provides whether the player can currently use the sub-element, temporary sub-elements included.
     *
     * @param player The player.
     * @param subElement The sub-element.
     * @return True if the player has the sub-element.
     */
    public static boolean hasSubElement(Player player, Element.SubElement subElement) {
        BendingPlayer bendingPlayer = BendingPlayer.getBendingPlayer(player);
        return Objects.nonNull(bendingPlayer) && bendingPlayer.hasSubElement(subElement);
    }

    /**
     * Cycles through online players and applies the effects and scale of the Aranarthium set each one is wearing.
     */
    public static void applyArmorEffects() {
        for (AranarthPlayer aranarthPlayer : AranarthUtils.getAranarthPlayers().values()) {
            if (Objects.isNull(aranarthPlayer.getUsername())) {
                continue;
            }
            Player player = Bukkit.getPlayer(aranarthPlayer.getUsername());
            if (Objects.nonNull(player)) {
                applyArmorEffects(player);
            }
        }
    }

    /**
     * Applies the effects and scale of the Aranarthium set the player is wearing.
     *
     * @param player The player.
     */
    public static void applyArmorEffects(Player player) {
        ItemStack[] armor = player.getInventory().getArmorContents();
        if (Objects.nonNull(armor[0]) && Objects.nonNull(armor[1]) && Objects.nonNull(armor[2]) && Objects.nonNull(armor[3])) {
            applySetEffects(player);
        }
        applyAranarthiumScale(player);
    }

    /**
     * Applies the potion effects of the full set the player is wearing, if any.
     */
    private static void applySetEffects(Player player) {
        String set = getWornSet(player);
        if (Objects.isNull(set)) {
            return;
        }

        switch (set) {
            case "aquatic" -> AquaticArmorUtils.applySetEffects(player);
            case "ardent" -> ArdentArmorUtils.applySetEffects(player);
            case "dwarven" -> DwarvenArmorUtils.applySetEffects(player);
            case "elven" -> ElvenArmorUtils.applySetEffects(player);
            case "scorched" -> ScorchedArmorUtils.applySetEffects(player);
            case "soulbound" -> SoulboundArmorUtils.applySetEffects(player);
            case "echo" -> EchoArmorUtils.applySetEffects(player);
            case "fae" -> FaeArmorUtils.applySetEffects(player);
            default -> {
            }
        }
    }

    /**
     * Updates the wearers and applies the effects and scale of the player's Aranarthium set on the next tick, once a
     * teleport, respawn, inventory switch or armor change has finished.
     *
     * @param player The player.
     */
    public static void applyArmorEffectsNextTick(Player player) {
        Bukkit.getScheduler().runTaskLater(AranarthCore.getInstance(), () -> {
            if (player.isOnline()) {
                refreshWearers();
                applyArmorEffects(player);
            }
        }, 1L);
    }

    /**
     * Applies or resets the player's scale and step height based on their Aranarthium set and size toggle.
     *
     * @param player The player.
     */
    public static void applyAranarthiumScale(Player player) {
        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
        if (Objects.nonNull(aranarthPlayer) && aranarthPlayer.isSizeScaleEnabled() && aranarthPlayer.getCombatLogTime().isEmpty()) {
            String set = getWornSet(player);
            setPlayerScale(player, getSetScale(set), "elven".equals(set) ? 1.0 : 0.6);
            return;
        }
        resetAranarthiumScale(player);
    }

    /**
     * Puts the player back to the normal scale and step height.
     *
     * @param player The player.
     */
    public static void resetAranarthiumScale(Player player) {
        setPlayerScale(player, NORMAL_SCALE, 0.6);
    }

    private static void setPlayerScale(Player player, double scale, double stepHeight) {
        AttributeInstance scaleAttribute = player.getAttribute(Attribute.SCALE);
        if (Objects.nonNull(scaleAttribute)) {
            scaleAttribute.setBaseValue(scale);
        }
        AttributeInstance stepAttribute = player.getAttribute(Attribute.STEP_HEIGHT);
        if (Objects.nonNull(stepAttribute)) {
            stepAttribute.setBaseValue(stepHeight);
        }
    }

    /**
     * Sends an Aranarthium armor particle to every player near the wearer.
     *
     * @param wearer The player wearing the Aranarthium piece.
     * @param particle The particle.
     * @param at Where to spawn it.
     * @param count The base number of particles, before scaling.
     * @param offsetX The X offset.
     * @param offsetY The Y offset.
     * @param offsetZ The Z offset.
     * @param extra The extra particle data, typically the speed.
     * @param data The particle data (e.g. dust options), or null.
     */
    public static <T> void spawn(Player wearer, Particle particle, Location at, int count,
            double offsetX, double offsetY, double offsetZ, double extra, T data) {
        // An invisible or spectating wearer must not be given away by their trail, so only they see it
        boolean selfOnly = wearer.getGameMode() == GameMode.SPECTATOR || wearer.hasPotionEffect(PotionEffectType.INVISIBILITY);
        for (Player viewer : wearer.getWorld().getPlayers()) {
            if (!viewer.equals(wearer) && (selfOnly || !viewer.canSee(wearer))) {
                continue;
            }
            if (viewer.getLocation().distanceSquared(at) > VIEW_RANGE * VIEW_RANGE) {
                continue;
            }
            AranarthPlayer viewerAranarthPlayer = AranarthUtils.getPlayer(viewer.getUniqueId());
            if (Objects.nonNull(viewerAranarthPlayer) && viewerAranarthPlayer.isAranarthiumParticlesDisabled()) {
                continue;
            }
            int percent = Objects.isNull(viewerAranarthPlayer) ? 100 : viewerAranarthPlayer.getParticleNum();
            int amount = scaleCount(Math.max(count, 1), percent);
            if (amount == 0) {
                continue;
            }
            if (count == 0) {
                for (int i = 0; i < amount; i++) {
                    viewer.spawnParticle(particle, at, 0, offsetX, offsetY, offsetZ, extra, data);
                }
            } else {
                viewer.spawnParticle(particle, at, amount, offsetX, offsetY, offsetZ, extra, data);
            }
        }
    }

    /**
     * Sends a particle on a target to each nearby player separately, following each viewer's particle settings. A
     * hidden target (vanished, invisible or spectating) is only given away to the wearer.
     *
     * @param wearer The Aranarthium wearer the effect belongs to.
     * @param target The target the particle shows on.
     * @param particle The particle.
     * @param at Where to spawn it.
     * @param count The base number of particles, before scaling.
     * @param spread The offset on every axis.
     * @param data The particle data (e.g. dust options), or null.
     */
    public static <T> void spawnOnTarget(Player wearer, LivingEntity target, Particle particle, Location at, int count,
            double spread, T data) {
        boolean wearerOnly = target.isInvisible() || target.hasPotionEffect(PotionEffectType.INVISIBILITY)
                || (target instanceof Player targetPlayer && (targetPlayer.getGameMode() == GameMode.SPECTATOR
                || isVanished(targetPlayer)));
        for (Player viewer : at.getWorld().getPlayers()) {
            if (wearerOnly ? !viewer.equals(wearer) : (!viewer.equals(target) && !viewer.canSee(target))) {
                continue;
            }
            if (hasEffectsDisabled(viewer) || viewer.getLocation().distanceSquared(at) > VIEW_RANGE * VIEW_RANGE) {
                continue;
            }
            AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(viewer.getUniqueId());
            int percent = Objects.isNull(aranarthPlayer) ? 100 : aranarthPlayer.getParticleNum();
            int amount = scaleCount(count, percent);
            if (amount > 0) {
                viewer.spawnParticle(particle, at, amount, spread, spread, spread, 0, data);
            }
        }
    }

    /**
     * Provides whether the viewer turned Aranarthium particles off.
     *
     * @param viewer The viewer.
     * @return True if the viewer sees no Aranarthium particles.
     */
    public static boolean hasEffectsDisabled(Player viewer) {
        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(viewer.getUniqueId());
        return Objects.nonNull(aranarthPlayer) && aranarthPlayer.isAranarthiumParticlesDisabled();
    }

    /**
     * Provides whether the player is vanished.
     *
     * @param player The player.
     * @return True if the player is vanished.
     */
    public static boolean isVanished(Player player) {
        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
        return Objects.nonNull(aranarthPlayer) && aranarthPlayer.isVanished();
    }

    /**
     * Scales a particle count by a /particles percentage, rounding the remainder randomly so small counts
     * still thin out smoothly (e.g. 1 particle at 50% shows half the time).
     */
    private static int scaleCount(int count, int percent) {
        if (percent == 100) {
            return count;
        }
        double scaled = count * (percent / 100.0);
        int whole = (int) scaled;
        return ThreadLocalRandom.current().nextDouble() < scaled - whole ? whole + 1 : whole;
    }

    /**
     * Plays an Aranarthium sound to every player within hearing range, each at their own Aranarthium volume from
     * {@code /sounds}. A spectating wearer is only heard by themselves, and a vanished one by those who can see them.
     *
     * @param wearer The player wearing the Aranarthium set, or null if they are offline.
     * @param at Where the sound plays.
     * @param sound The sound.
     * @param volume The volume at full Aranarthium volume.
     * @param pitch The pitch.
     */
    public static void playSound(Player wearer, Location at, Sound sound, float volume, float pitch) {
        boolean isSelfOnly = Objects.nonNull(wearer) && wearer.getGameMode() == GameMode.SPECTATOR;
        double range = HEARING_RANGE * Math.max(1, volume);
        for (Player listener : at.getWorld().getPlayers()) {
            if (Objects.nonNull(wearer) && !listener.equals(wearer) && (isSelfOnly || !listener.canSee(wearer))) {
                continue;
            }
            if (listener.getLocation().distanceSquared(at) > range * range) {
                continue;
            }
            playScaledSound(listener, at, sound, volume, pitch);
        }
    }

    /**
     * Plays an Aranarthium sound to the wearer only, at their Aranarthium volume from {@code /sounds}.
     *
     * @param wearer The player wearing the Aranarthium set.
     * @param at Where the sound plays.
     * @param sound The sound.
     * @param volume The volume at full Aranarthium volume.
     * @param pitch The pitch.
     */
    public static void playWearerSound(Player wearer, Location at, Sound sound, float volume, float pitch) {
        playScaledSound(wearer, at, sound, volume, pitch);
    }

    private static void playScaledSound(Player listener, Location at, Sound sound, float volume, float pitch) {
        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(listener.getUniqueId());
        int percent = Objects.isNull(aranarthPlayer) ? 100 : aranarthPlayer.getAranarthiumSoundVolume();
        if (percent > 0) {
            listener.playSound(at, sound, volume * (percent / 100f), pitch);
        }
    }
}
