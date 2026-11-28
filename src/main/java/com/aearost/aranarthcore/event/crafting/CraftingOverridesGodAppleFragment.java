package com.aearost.aranarthcore.event.crafting;

import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import org.bukkit.Material;
import org.bukkit.entity.HumanEntity;
import org.bukkit.event.block.CrafterCraftEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.Objects;

import static com.aearost.aranarthcore.objects.CustomKeys.GOD_APPLE_FRAGMENT;

/**
 * Handles the overrides when crafting involving God Apple Fragments.
 */
public class CraftingOverridesGodAppleFragment {

    public void onCrafterCraft(CrafterCraftEvent e, ItemStack is) {
        ItemMeta meta = is.getItemMeta();
        ItemStack result = e.getResult();
        if (is.getType() == Material.GOLD_NUGGET) {
            if (result.getType() == Material.ENCHANTED_GOLDEN_APPLE) {
                if (Objects.isNull(meta) || !meta.getPersistentDataContainer().has(GOD_APPLE_FRAGMENT)) {
                    e.setCancelled(true);
                }
            } else {
                if (Objects.nonNull(meta) && meta.getPersistentDataContainer().has(GOD_APPLE_FRAGMENT)) {
                    e.setCancelled(true);
                }
            }
        }
    }

    public void onCraft(CraftItemEvent e, ItemStack is, HumanEntity player) {
        ItemMeta meta = is.getItemMeta();
        ItemStack result = e.getRecipe().getResult();
        if (is.getType() == Material.GOLD_NUGGET) {
            if (result.getType() == Material.ENCHANTED_GOLDEN_APPLE) {
                // A normal gold nugget is used as an ingredient instead of a god apple fragment
                if (Objects.isNull(meta) || !meta.getPersistentDataContainer().has(GOD_APPLE_FRAGMENT)) {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "crafting.must_use_item", "item", "God Apple Fragment")));
                    e.setCancelled(true);
                }
            } else {
                // A god apple fragment is used as an ingredient incorrectly
                if (meta.getPersistentDataContainer().has(GOD_APPLE_FRAGMENT)) {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "crafting.special_item_restricted", "item", "God Apple Fragment")));
                    e.setCancelled(true);
                }
            }
        }
    }
}
