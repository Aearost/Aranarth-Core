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

import static com.aearost.aranarthcore.objects.CustomKeys.CHORUS_DIAMOND;
import static com.aearost.aranarthcore.objects.CustomKeys.HOMEPAD;

/**
 * Handles the overrides when crafting involving a Chorus Diamond.
 */
public class CraftingOverridesChorusDiamond {

    public void onCrafterCraft(CrafterCraftEvent e, ItemStack is) {
        ItemMeta meta = is.getItemMeta();
        if (e.getResult().hasItemMeta()) {
            ItemMeta resultMeta = e.getResult().getItemMeta();
            if (is.getType() == Material.DIAMOND) {
                if (resultMeta.getPersistentDataContainer().has(HOMEPAD)) {
                    if (Objects.isNull(meta) || !meta.getPersistentDataContainer().has(CHORUS_DIAMOND)) {
                        e.setCancelled(true);
                    }
                } else {
                    if (Objects.nonNull(meta) && meta.getPersistentDataContainer().has(CHORUS_DIAMOND)) {
                        e.setCancelled(true);
                    }
                }
            }
        } else {
            if (Objects.nonNull(meta) && meta.getPersistentDataContainer().has(CHORUS_DIAMOND)) {
                e.setCancelled(true);
            }
        }
    }

    public void onCraft(CraftItemEvent e, ItemStack is, HumanEntity player) {
        ItemMeta meta = is.getItemMeta();
        if (e.getRecipe().getResult().hasItemMeta()) {
            ItemMeta resultMeta = e.getRecipe().getResult().getItemMeta();
            if (is.getType() == Material.DIAMOND) {
                if (resultMeta.getPersistentDataContainer().has(HOMEPAD)) {
                    // A normal diamond is used as an ingredient instead of a chorus diamond
                    if (!meta.getPersistentDataContainer().has(CHORUS_DIAMOND)) {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "crafting.must_use_item", "item", "Chorus Diamond")));
                        e.setCancelled(true);
                    }
                } else {
                    // A chorus diamond is used as an ingredient incorrectly
                    if (meta.getPersistentDataContainer().has(CHORUS_DIAMOND)) {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "crafting.special_item_restricted", "item", "Chorus Diamond")));
                        e.setCancelled(true);
                    }
                }
            }
        } else {
            // Result has no meta, therefore not requiring Chorus Diamonds
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "crafting.special_item_restricted", "item", "Chorus Diamond")));
            e.setCancelled(true);
        }
    }
}
