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

import static com.aearost.aranarthcore.objects.CustomKeys.HONEY_GLAZED_HAM;

/**
 * Handles the overrides when crafting involving Honey Glazed Ham.
 */
public class CraftingOverridesHoneyGlazedHam {

    public void onCrafterCraft(CrafterCraftEvent e, ItemStack is) {
        ItemMeta meta = is.getItemMeta();
        if (is.getType() == Material.COOKED_PORKCHOP) {
            if (Objects.nonNull(meta) && meta.getPersistentDataContainer().has(HONEY_GLAZED_HAM)) {
                e.setCancelled(true);
            }
        }
    }

    public void onCraft(CraftItemEvent e, ItemStack is, HumanEntity player) {
        ItemMeta meta = is.getItemMeta();
        if (e.getRecipe().getResult().hasItemMeta()) {
            ItemMeta resultMeta = e.getRecipe().getResult().getItemMeta();
            if (is.getType() == Material.COOKED_PORKCHOP) {
                if (meta.getPersistentDataContainer().has(HONEY_GLAZED_HAM)) {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "crafting.special_item_restricted", "item", "Honey Glazed Ham")));
                    e.setCancelled(true);
                }
            }
        } else {
            // Result has no meta, therefore not requiring Honey Glazed Ham
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "crafting.special_item_restricted", "item", "Honey Glazed Ham")));
            e.setCancelled(true);
        }
    }
}
