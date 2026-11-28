package com.aearost.aranarthcore.event.player;

import org.bukkit.Material;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionType;

import java.util.Objects;

/**
 * Prevents players from adding non-potion items to the potion inventory.
 */
public class GuiPotionPreventNonPotionAdd {

    public void execute(InventoryClickEvent e) {
        if (e.getView().getType() == InventoryType.CHEST) {
            // If the user did not click a slot
            if (Objects.isNull(e.getClickedInventory())) {
                return;
            }

            // If adding a new item to the potions inventory
            if (e.getClickedInventory().getType() == InventoryType.PLAYER) {
                ItemStack clickedItem = e.getClickedInventory().getItem(e.getSlot());
                // Ensures a non-empty slot is clicked
                if (Objects.isNull(clickedItem)) {
                    // If placing potion back into player slots
                    if (Objects.nonNull(e.getCursor())) {
                        return;
                    }
                    e.setCancelled(true);
                }

                if (clickedItem.getType() != Material.POTION
                        && clickedItem.getType() != Material.SPLASH_POTION
                        && clickedItem.getType() != Material.LINGERING_POTION) {
                    e.setCancelled(true);
                } else {
                    PotionMeta meta = (PotionMeta) clickedItem.getItemMeta();
                    // Prevent potions without effects from being added (water bottles are allowed as a waterbending source)
                    if (meta.getBasePotionType() == PotionType.AWKWARD ||
                            meta.getBasePotionType() == PotionType.MUNDANE ||
                            meta.getBasePotionType() == PotionType.THICK) {
                        // Allows mcMMO potions to be placed in the inventory
                        if (meta.getCustomEffects().isEmpty()) {
                            e.setCancelled(true);
                        }
                    }
                }
            }
        }
    }
}
