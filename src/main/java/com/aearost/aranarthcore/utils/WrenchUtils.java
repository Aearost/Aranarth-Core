package com.aearost.aranarthcore.utils;

import org.bukkit.GameMode;
import org.bukkit.Sound;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.persistence.PersistentDataType;

import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;

import static com.aearost.aranarthcore.objects.CustomKeys.WRENCH;

/**
 * Provides the logic shared by everything a Wrench can be used on.
 */
public class WrenchUtils {

    /**
     * Provides whether the item is a Wrench.
     *
     * @param item The item, or null.
     * @return True if the item is a Wrench.
     */
    public static boolean isWrench(ItemStack item) {
        return Objects.nonNull(item) && item.hasItemMeta()
                && item.getItemMeta().getPersistentDataContainer().has(WRENCH, PersistentDataType.STRING);
    }

    /**
     * Uses one durability of the Wrench in the player's hand, following Unbreaking and using none in Creative. The
     * Wrench is removed once it has no durability left.
     *
     * @param player The player holding the Wrench.
     * @param hand The hand holding the Wrench.
     * @return True if the Wrench is still intact.
     */
    public static boolean useDurability(Player player, EquipmentSlot hand) {
        ItemStack wrench = player.getInventory().getItem(hand);
        if (player.getGameMode() == GameMode.CREATIVE || !(wrench.getItemMeta() instanceof Damageable meta)) {
            return true;
        }

        int unbreakingLevel = meta.getEnchantLevel(Enchantment.UNBREAKING);
        if (ThreadLocalRandom.current().nextInt(unbreakingLevel + 1) != 0) {
            return true;
        }

        int newDamage = meta.getDamage() + 1;
        if (newDamage >= meta.getMaxDamage()) {
            player.getInventory().setItem(hand, null);
            player.playSound(player.getLocation(), Sound.ENTITY_ITEM_BREAK, 1f, 1f);
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "wrench.broken")));
            return false;
        }

        meta.setDamage(newDamage);
        wrench.setItemMeta(meta);
        player.getInventory().setItem(hand, wrench);
        return true;
    }
}
