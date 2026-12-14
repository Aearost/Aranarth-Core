package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.items.produce.ProduceType;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.Consumable;
import io.papermc.paper.datacomponent.item.FoodProperties;
import io.papermc.paper.datacomponent.item.consumable.ItemUseAnimation;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.Objects;

import static com.aearost.aranarthcore.objects.CustomKeys.GOD_APPLE_FRAGMENT;

/**
 * Handles eating God Apple Fragments, which restore as much hunger as a berry and give half a heart of absorption, like
 * a tiny golden apple.
 */
public class GodAppleFragmentUtils {

    /** The hunger restored, the same as Sweet Berries. */
    private static final int NUTRITION = 2;
    /** The saturation restored, the same as Sweet Berries. */
    private static final float SATURATION = 0.4F;
    private static final double ABSORPTION_PER_FRAGMENT = 1.0; // Half a heart
    /** How long the absorption lasts, the same as a Golden Apple. */
    private static final int ABSORPTION_TICKS = 2400;

    /**
     * Determines whether the item is a God Apple Fragment.
     *
     * @param item The item.
     * @return True if the item is a God Apple Fragment.
     */
    public static boolean isFragment(ItemStack item) {
        return Objects.nonNull(item) && item.getType() == Material.GOLD_NUGGET && item.hasItemMeta()
                && item.getItemMeta().getPersistentDataContainer().has(GOD_APPLE_FRAGMENT);
    }

    /**
     * Makes a God Apple Fragment edible. Like a Golden Apple, it can be eaten at full hunger.
     *
     * @param item The God Apple Fragment.
     */
    public static void makeEdible(ItemStack item) {
        item.setData(DataComponentTypes.FOOD, FoodProperties.food().nutrition(NUTRITION).saturation(SATURATION)
                .canAlwaysEat(true).build());
        item.setData(DataComponentTypes.CONSUMABLE, Consumable.consumable().consumeSeconds(ProduceType.SMALL_FRUIT_EAT_SECONDS)
                .animation(ItemUseAnimation.EAT).build());
    }

    /**
     * Makes a God Apple Fragment from before they could be eaten edible, so it can be eaten and stacks with new ones.
     *
     * @param item The item.
     * @return True if the item was changed.
     */
    public static boolean migrateItem(ItemStack item) {
        if (!isFragment(item) || item.hasData(DataComponentTypes.CONSUMABLE)) {
            return false;
        }

        makeEdible(item);
        return true;
    }

    /**
     * Makes every old God Apple Fragment in the inventory edible.
     *
     * @param inventory The inventory to scan.
     */
    public static void migrateInventory(Inventory inventory) {
        for (int i = 0; i < inventory.getSize(); i++) {
            ItemStack item = inventory.getItem(i);
            if (migrateItem(item)) {
                inventory.setItem(i, item);
            }
        }
    }

    /**
     * Gives half a heart of absorption to a player eating a God Apple Fragment, up to the most absorption their
     * Absorption effect allows. Without a stronger effect, eating more fragments stacks up to two hearts.
     *
     * @param e The event.
     */
    public static void handleConsume(PlayerItemConsumeEvent e) {
        if (!isFragment(e.getItem())) {
            return;
        }

        Player player = e.getPlayer();
        // Applied once the event is over, as another listener may still cancel the eating
        Bukkit.getScheduler().runTask(AranarthCore.getInstance(), () -> {
            if (e.isCancelled() || !player.isOnline()) {
                return;
            }

            giveAbsorption(player);
        });
    }

    /**
     * Gives the player the half a heart of absorption of one God Apple Fragment, up to the most absorption their
     * Absorption effect allows.
     *
     * @param player The player.
     */
    public static void giveAbsorption(Player player) {
        double absorption = player.getAbsorptionAmount();
        PotionEffect current = player.getPotionEffect(PotionEffectType.ABSORPTION);
        if (Objects.isNull(current) || current.getAmplifier() == 0 && !current.isInfinite() && current.getDuration() < ABSORPTION_TICKS) {
            // Adding the effect fills the absorption to its full two hearts, so it is set back down below
            player.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, ABSORPTION_TICKS, 0));
        }
        // The absorption is capped by the server at the most the player's Absorption effect allows
        player.setAbsorptionAmount(absorption + ABSORPTION_PER_FRAGMENT);
    }
}
