package com.aearost.aranarthcore.utils;

import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.Objects;

import static com.aearost.aranarthcore.objects.CustomKeys.ARMOR_STAND_LOCKED;
import static com.aearost.aranarthcore.objects.CustomKeys.ARMOR_STAND_SCALED;

/**
 * Provides the lock and size of armor stands, which are both changed with a Wrench.
 */
public class ArmorStandUtils {

    /**
     * Uses the Wrench in the player's main hand on the armor stand. Sneaking locks or unlocks it, and otherwise it
     * switches between the normal size and the size of the Aranarthium set it wears.
     *
     * @param player The player holding the Wrench.
     * @param armorStand The armor stand.
     */
    public static void useWrench(Player player, ArmorStand armorStand) {
        if (AranarthUtils.isPhysicallySneaking(player.getUniqueId())) {
            toggleLock(player, armorStand);
        } else {
            toggleScale(player, armorStand);
        }
    }

    private static void toggleLock(Player player, ArmorStand armorStand) {
        if (!player.hasPermission("aranarth.armorstand.lock")) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "lock.no_permission_lock")));
            return;
        }

        boolean isLocking = !isLocked(armorStand);
        PersistentDataContainer container = armorStand.getPersistentDataContainer();
        if (isLocking) {
            container.set(ARMOR_STAND_LOCKED, PersistentDataType.BYTE, (byte) 1);
        } else {
            container.remove(ARMOR_STAND_LOCKED);
        }
        setMovable(armorStand, !isLocking);

        player.playSound(armorStand.getLocation(), Sound.BLOCK_ANVIL_PLACE, 1.0F, 1.0F);
        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, isLocking ? "wrench.stand_locked" : "wrench.stand_unlocked")));
        WrenchUtils.useDurability(player, EquipmentSlot.HAND);
    }

    private static void toggleScale(Player player, ArmorStand armorStand) {
        if (getArmorScale(armorStand) == AranarthiumUtils.NORMAL_SCALE) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "wrench.stand_no_size")));
            return;
        }

        PersistentDataContainer container = armorStand.getPersistentDataContainer();
        boolean isScaling = !container.has(ARMOR_STAND_SCALED, PersistentDataType.BYTE);
        if (isScaling) {
            container.set(ARMOR_STAND_SCALED, PersistentDataType.BYTE, (byte) 1);
            refreshScale(armorStand);
        } else {
            container.remove(ARMOR_STAND_SCALED);
            setScale(armorStand, AranarthiumUtils.NORMAL_SCALE);
        }

        player.playSound(player, Sound.BLOCK_METAL_PLACE, 1F, 0.5F);
        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, isScaling ? "wrench.stand_scaled" : "wrench.stand_normal")));
        WrenchUtils.useDurability(player, EquipmentSlot.HAND);
    }

    /**
     * Updates the size of an armor stand set to match its armor. Any other armor stand is left alone.
     *
     * @param armorStand The armor stand.
     */
    public static void refreshScale(ArmorStand armorStand) {
        if (armorStand.getPersistentDataContainer().has(ARMOR_STAND_SCALED, PersistentDataType.BYTE)) {
            setScale(armorStand, getArmorScale(armorStand));
        }
    }

    private static double getArmorScale(ArmorStand armorStand) {
        return AranarthiumUtils.getSetScale(AranarthiumUtils.getFullSet(armorStand.getEquipment()));
    }

    private static void setScale(ArmorStand armorStand, double scale) {
        AttributeInstance scaleAttribute = armorStand.getAttribute(Attribute.SCALE);
        if (Objects.nonNull(scaleAttribute)) {
            scaleAttribute.setBaseValue(scale);
        }
    }

    /**
     * Provides the armor stand's current size.
     *
     * @param armorStand The armor stand.
     * @return The scale, where 1 is the normal size.
     */
    public static double getScale(ArmorStand armorStand) {
        AttributeInstance scaleAttribute = armorStand.getAttribute(Attribute.SCALE);
        return Objects.isNull(scaleAttribute) ? AranarthiumUtils.NORMAL_SCALE : scaleAttribute.getValue();
    }

    /**
     * Provides whether the armor stand is locked in place.
     *
     * @param armorStand The armor stand.
     * @return True if the armor stand is locked.
     */
    public static boolean isLocked(ArmorStand armorStand) {
        return armorStand.getPersistentDataContainer().has(ARMOR_STAND_LOCKED, PersistentDataType.BYTE);
    }

    /**
     * Changes whether the armor stand can move and fall.
     *
     * @param armorStand The armor stand.
     * @param isMovable True if the armor stand can move and fall.
     */
    public static void setMovable(ArmorStand armorStand, boolean isMovable) {
        armorStand.setCanMove(isMovable);
        armorStand.setGravity(isMovable);
    }
}
