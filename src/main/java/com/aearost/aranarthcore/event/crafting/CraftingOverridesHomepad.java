package com.aearost.aranarthcore.event.crafting;

import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import org.bukkit.Material;
import org.bukkit.entity.HumanEntity;
import org.bukkit.event.block.CrafterCraftEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.Objects;

import static com.aearost.aranarthcore.objects.CustomKeys.HOMEPAD;

/**
 * Handles the overrides when crafting involving Homepads.
 */
public class CraftingOverridesHomepad {

    public void onCrafterCraft(CrafterCraftEvent e, ItemStack is) {
        if (!AranarthUtils.isSmpWorld(e.getBlock().getWorld().getName())) {
            e.setCancelled(true);
            return;
        }
        ItemMeta meta = is.getItemMeta();
        if (is.getType() == Material.HEAVY_WEIGHTED_PRESSURE_PLATE) {
            if (Objects.nonNull(meta) && meta.getPersistentDataContainer().has(HOMEPAD)) {
                e.setCancelled(true);
            }
        }
    }

    public void onCraft(CraftItemEvent e, ItemStack is, HumanEntity player) {
        if (!AranarthUtils.isSmpWorld(player.getLocation().getWorld().getName())) {
            e.setCancelled(true);
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "crafting.homepad_world")));
            return;
        } else {
            ItemMeta meta = is.getItemMeta();
            if (is.getType() == Material.HEAVY_WEIGHTED_PRESSURE_PLATE) {
                if (meta.getPersistentDataContainer().has(HOMEPAD)) {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "crafting.special_item_restricted", "item", "Homepad")));
                    e.setCancelled(true);
                }
            }
        }
    }
}
