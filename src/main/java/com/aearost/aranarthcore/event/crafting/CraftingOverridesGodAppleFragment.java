package com.aearost.aranarthcore.event.crafting;

import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.GodAppleFragmentUtils;
import com.aearost.aranarthcore.utils.Lang;
import org.bukkit.Material;
import org.bukkit.entity.HumanEntity;
import org.bukkit.event.block.CrafterCraftEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.inventory.ItemStack;

/**
 * Handles the overrides when crafting involving God Apple Fragments.
 */
public class CraftingOverridesGodAppleFragment {

    /**
     * Stops a Crafter from making a God Apple without God Apple Fragments, or using a fragment in any other recipe.
     *
     * @param e The event.
     * @param ingredient The ingredient being checked.
     */
    public void onCrafterCraft(CrafterCraftEvent e, ItemStack ingredient) {
        if (ingredient.getType() != Material.GOLD_NUGGET) {
            return;
        }

        boolean isFragment = GodAppleFragmentUtils.isFragment(ingredient);
        boolean isGodApple = e.getResult().getType() == Material.ENCHANTED_GOLDEN_APPLE;
        if (isGodApple != isFragment) {
            e.setCancelled(true);
        }
    }

    /**
     * Stops a player from crafting a God Apple without God Apple Fragments, or using a fragment in any other recipe.
     *
     * @param e The event.
     * @param ingredient The ingredient being checked.
     * @param player The player crafting.
     */
    public void onCraft(CraftItemEvent e, ItemStack ingredient, HumanEntity player) {
        if (ingredient.getType() != Material.GOLD_NUGGET) {
            return;
        }

        boolean isFragment = GodAppleFragmentUtils.isFragment(ingredient);
        if (e.getRecipe().getResult().getType() == Material.ENCHANTED_GOLDEN_APPLE) {
            // A normal gold nugget is used as an ingredient instead of a god apple fragment
            if (!isFragment) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "crafting.must_use_item", "item", "God Apple Fragment")));
                e.setCancelled(true);
            }
        } else if (isFragment) {
            // A god apple fragment is used as an ingredient incorrectly
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "crafting.special_item_restricted", "item", "God Apple Fragment")));
            e.setCancelled(true);
        }
    }
}
