package com.aearost.aranarthcore.event.player;

import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.CropUtils;
import com.aearost.aranarthcore.utils.Lang;
import org.bukkit.Sound;
import org.bukkit.block.ShulkerBox;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;

import java.util.Map;
import java.util.Objects;

/**
 * Automatically places picked up items that have incomplete stacks in a shulker
 * box into that stack. This only works when you have at least 1 free inventory slot.
 */
public class ShulkerItemPickup {

    public void execute(EntityPickupItemEvent e) {
        if (e.isCancelled()) {
            return;
        }
        Player player = (Player) e.getEntity();
        ItemStack pickupItem = e.getItem().getItemStack();
        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
        if (AranarthUtils.getBlacklistMethod(player, aranarthPlayer, pickupItem) != -1) {
            return;
        }

        // An item that lay on the ground over a month change still carries the old seasonal lore
        if (CropUtils.hasSeasonalLore(pickupItem)) {
            CropUtils.updateSeedLore(pickupItem, player.getWorld());
        }

        int amountRemaining = pickupItem.getAmount();

        // Skip the logic if the item being picked up is a shulker box
        if (pickupItem.getItemMeta() instanceof BlockStateMeta im) {
            if (im.getBlockState() instanceof ShulkerBox) {
                return;
            }
        }

        ItemStack[] inventory = player.getInventory().getStorageContents();
        for (ItemStack is : inventory) {
            // Skip the slot if it's empty
            if (Objects.nonNull(is)) {
                if (is.getItemMeta() instanceof BlockStateMeta im) {
                    if (im.getBlockState() instanceof ShulkerBox shulker) {
                        if (!aranarthPlayer.isAddingToShulker()) {
                            return;
                        }

                        if (player.getOpenInventory().getTitle().equals(Lang.getFor(player, "gui.shulker.title")) &&
                                player.getOpenInventory().getType() == InventoryType.CHEST) {
                            e.setCancelled(true);
                            return;
                        }

                        if (!player.hasPermission("aranarth.shulker")) {
                            return;
                        }

                        Inventory shulkerInventory = shulker.getInventory();
                        // After the month changes, its produce would no longer match the freshly picked up item
                        if (CropUtils.hasSeasonalLore(pickupItem)) {
                            CropUtils.refreshInventory(shulkerInventory, player.getWorld());
                        }

                        // Cycle through all slots in slots that are shulker boxes
                        for (int shulkerSlot = 0; shulkerSlot < shulkerInventory
                                .getContents().length; shulkerSlot++) {
                            ItemStack shulkerStack = shulkerInventory.getContents()[shulkerSlot];
                            // Skips the slot in the shulker box if it's empty
                            if (Objects.nonNull(shulkerStack)) {
                                if (shulkerStack.isSimilar(pickupItem)) {
                                    int amountBefore = amountRemaining;
                                    // Logic to add to the shulker box stack
                                    while (amountRemaining > 0) {
                                        // Fill up an empty stack until it's full while removing one amount each
                                        // iteration
                                        if (shulkerStack.getAmount() < shulkerStack.getMaxStackSize()) {
                                            shulkerStack.setAmount(shulkerStack.getAmount() + 1);
                                            amountRemaining--;
                                        } else {
                                            break;
                                        }
                                    }
                                    // Only cancel and remove if something was actually placed into the shulker.
                                    // If the matching stack was already full, amountRemaining is unchanged and
                                    // we must not cancel, otherwise the item gets re-dropped in an infinite loop.
                                    if (amountRemaining < amountBefore) {
                                        e.setCancelled(true);
                                        e.getItem().remove();
                                        shulkerInventory.setItem(shulkerSlot, shulkerStack);
                                        shulker.update();
                                        im.setBlockState(shulker);
                                        is.setItemMeta(im);
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // If there was quantity put in a shulker box and quantity remains
        if (e.isCancelled()) {
            player.playSound(player, Sound.ENTITY_ITEM_PICKUP, 0.2F, 2F);
            if (amountRemaining > 0) {
                pickupItem.setAmount(amountRemaining);
                Map<Integer, ItemStack> leftovers = player.getInventory().addItem(pickupItem);
                if (!leftovers.isEmpty()) {
                    leftovers.values().forEach(item -> player.getWorld().dropItem(player.getLocation(), item));
                }
            }
        }
    }
}
